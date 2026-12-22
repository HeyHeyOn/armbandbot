package com.heyheyon.armbandbot

import android.net.Uri
import android.os.Build
import android.webkit.*
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.SubcomposeAsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal const val MOBILE_REFERER = "https://m.dcinside.com/"

internal fun snapshotImageRequest(context: android.content.Context, url:String, referer:String=MOBILE_REFERER) =
    ImageRequest.Builder(context).data(url).setHeader("Referer",referer)
        .setHeader("User-Agent","Mozilla/5.0 (Linux; Android 15; Mobile)")
        .decoderFactory(if (Build.VERSION.SDK_INT >= 28) ImageDecoderDecoder.Factory() else GifDecoder.Factory())
        .build()

@Composable
private fun SnapshotPicture(url:String, sticker:Boolean, small:Boolean) {
    val context=LocalContext.current
    val modifier=if(sticker) Modifier.size(if(small) 84.dp else 104.dp) else Modifier.fillMaxWidth()
    SubcomposeAsyncImage(
        model=remember(context,url) { snapshotImageRequest(context,url) },
        contentDescription=if(sticker) "디시콘" else "본문 이미지",
        modifier=modifier, contentScale=ContentScale.Fit,
        error={ Text(if(sticker) "디시콘 로드 실패" else "이미지를 불러올 수 없습니다.",fontSize=12.sp) },
    )
}

@Composable
internal fun SnapshotAttachment(media:BodyElement, small:Boolean, play:(BodyElement.Clip)->Unit, movie:(BodyElement.DcMovieElement)->Unit) {
    when(media) {
        is BodyElement.ImageElement -> SnapshotPicture(media.url,media.isDccon,small)
        is BodyElement.DcconRowElement -> LazyRow { items(media.urls) { SnapshotPicture(it,true,small) } }
        is BodyElement.TextSticker -> Box(
            Modifier.padding(vertical=5.dp).width(108.dp).heightIn(min=108.dp)
                .background(Color(0xff000000L + media.background.toLong(16)), RoundedCornerShape(10.dp)).padding(8.dp),
            contentAlignment=Alignment.Center
        ) {
            Text(media.text,color=Color(0xff000000L + media.foreground.toLong(16)),fontSize=17.sp,
                fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,lineHeight=21.sp)
        }
        is BodyElement.Clip -> FilledTonalButton(onClick={play(media)}) {
            Text(if(media.audio) "▶ 음성 재생" else "▶ 동영상 재생")
        }
        is BodyElement.DcMovieElement -> SnapshotDcMovieCard(media, Color.White,Color.Gray) {
            if(it.movieUrl.startsWith(MOBILE_REFERER)) play(BodyElement.Clip(it.movieUrl,false,it.postUrl)) else movie(it)
        }
        is BodyElement.TextElement -> Text(media.text,fontSize=12.sp)
    }
}

/** Only constructed after a tap. Native controls work without enabling JavaScript in saved HTML. */
@Composable
internal fun SnapshotPlayer(clip:BodyElement.Clip, back:()->Unit) {
    var src by remember(clip) { mutableStateOf<String?>(null) }
    var failed by remember(clip) { mutableStateOf(false) }
    var player by remember(clip) { mutableStateOf<VideoView?>(null) }
    var playing by remember(clip) { mutableStateOf(false) }
    var ready by remember(clip) { mutableStateOf(false) }
    var duration by remember(clip) { mutableIntStateOf(0) }
    var position by remember(clip) { mutableIntStateOf(0) }
    var seek by remember(clip) { mutableStateOf<Float?>(null) }
    val owner=LocalLifecycleOwner.current
    LaunchedEffect(playing, clip) {
        while (playing) {
            position = player?.currentPosition?.coerceAtLeast(0) ?: 0
            kotlinx.coroutines.delay(300)
        }
    }
    LaunchedEffect(clip) {
        src=withContext(Dispatchers.IO) { runCatching { SnapshotMedia.resolve(clip) }.getOrNull() }
        failed=src==null
    }
    DisposableEffect(clip,owner) {
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_PAUSE) { player?.pause();playing=false }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer);player?.stopPlayback();player=null }
    }
    Surface(Modifier.fillMaxSize(),color=Color(0xff151821)) {
        Column(Modifier.fillMaxSize().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            TextButton(onClick=back,modifier=Modifier.align(Alignment.Start)) { Text("← 돌아가기",color=Color.White) }
            if (clip.audio || failed) Spacer(Modifier.weight(1f))
            Text(if(clip.audio) "음성 메시지" else "동영상",fontWeight=FontWeight.Bold,color=Color.White)
            Spacer(Modifier.height(14.dp))
            if(failed) Text("미디어를 불러올 수 없습니다. 원본이 삭제됐거나 연결이 끊겼을 수 있습니다.",color=Color.LightGray)
            else {
                src?.let { url ->
                    AndroidView(factory={ ctx -> VideoView(ctx).apply {
                        player=this
                        setOnPreparedListener { media ->
                            duration = media.duration.coerceAtLeast(0)
                            ready = true
                            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                start()
                                playing = true
                            }
                        }
                        setOnCompletionListener { playing=false; position=duration }
                        setOnErrorListener { _,_,_ -> playing=false;failed=true;true }
                        setVideoURI(Uri.parse(url), mapOf("Referer" to clip.url))
                    } },modifier=if(clip.audio) Modifier.size(2.dp) else Modifier.fillMaxWidth().weight(1f))
                }
                if(!ready) CircularProgressIndicator()
                if (ready && duration > 0) {
                    val value = seek ?: position.toFloat().coerceIn(0f, duration.toFloat())
                    Slider(value = value, valueRange = 0f..duration.toFloat(),
                        onValueChange = { seek = it },
                        onValueChangeFinished = {
                            seek?.let { position=it.toInt(); player?.seekTo(position) }
                            seek=null
                        })
                    fun clock(ms: Int) = "%d:%02d".format(ms/60000, ms/1000%60)
                    Text(clock(value.toInt()) + " / " + clock(duration), color=Color.White)
                }
                if(ready) Button(onClick={
                    if(player?.isPlaying==true) { player?.pause();playing=false } else { player?.start();playing=true }
                }) { Text(if(playing) "일시 정지" else "재생") }
            }
            if (clip.audio || failed) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
internal fun SnapshotMobileWeb(path:String, modifier:Modifier, play:(BodyElement.Clip)->Unit) {
    var page by remember(path) { mutableStateOf<Pair<String,String>?>(null) }
    LaunchedEffect(path) {
        page=withContext(Dispatchers.IO) {
            runCatching {
                val file=File(path)
                val html=file.readText()
                snapshotWebViewBaseUrl(html,file.name) to MobileSnapshotLayout.forViewer(html)
            }.getOrElse { MOBILE_REFERER to "<p>저장된 페이지를 읽을 수 없습니다.</p>" }
        }
    }
    val (base,html)=page ?: return
    AndroidView(factory={ctx -> WebView(ctx).apply {
        settings.apply {
            userAgentString="Mozilla/5.0 (Linux; Android 15; Mobile)"
            javaScriptEnabled=false
            allowFileAccess=false
            allowContentAccess=false
            mediaPlaybackRequiresUserGesture=true
            mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportZoom(true)
            builtInZoomControls=true
            displayZoomControls=false
        }
        webViewClient=object:WebViewClient() {
            override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean {
                if(request.isForMainFrame && request.hasGesture()) {
                    val url=request.url.toString()
                    val voice=SnapshotMedia.voiceUrl(url)
                    val movie=DcMediaDetection.canonicalMovieUrl(url)
                    if(voice!=null) play(BodyElement.Clip(voice,true))
                    else if(movie!=null) play(BodyElement.Clip(movie,false,base))
                }
                return true
            }
        }
        loadDataWithBaseURL(if(html.contains("ab-evidence")) MOBILE_REFERER else base,html,"text/html","UTF-8",null)
    } }, modifier=modifier, onRelease={ it.stopLoading();it.destroy() })
}
