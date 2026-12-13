/*
 * 파일 목적: 사진·영상 UI 부품 — 썸네일 한 장, 썸네일 줄, 전체 화면 보기(사진은 Coil, 영상은 Media3 ExoPlayer).
 *
 * 작성 화면(아직 안 올린 content:// Uri)과 상세 화면(서버 URL) 둘 다 쓰므로 "모델" 대신 문자열 주소를 받는다.
 * Coil 은 http(s) URL 과 content:// Uri 를 모두 읽고, coil-video 가 영상의 첫 프레임을 썸네일로 뽑아 준다.
 */
package com.praylist.android.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.praylist.android.R

/**
 * 썸네일 한 장(정사각형). 영상이면 가운데 ▶.
 *
 * @param item 미디어.
 * @param onClick 탭(전체 화면 보기).
 * @param onRemove 삭제 ✕. null 이면 버튼 없음(상세 화면).
 * @param modifier 크기 등.
 */
@Composable
fun MediaThumbnail(item: MediaItemUi, onClick: () -> Unit, onRemove: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Box(modifier = modifier.aspectRatio(1f).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)) {
        AsyncImage(
            model = item.source,
            contentDescription = stringResource(if (item.isVideo) R.string.media_video else R.string.media_image),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
        )
        if (item.isVideo) {
            Box(
                modifier = Modifier.align(Alignment.Center).size(32.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White) }
        }
        onRemove?.let {
            IconButton(onClick = it, modifier = Modifier.align(Alignment.TopEnd).size(28.dp).padding(2.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.editor_media_remove),
                    tint = Color.White,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(3.dp),
                )
            }
        }
    }
}

/**
 * 가로로 넘기는 썸네일 줄.
 *
 * @param items 미디어들.
 * @param onClick 탭(어느 것).
 * @param onRemove 삭제. null 이면 버튼 없음.
 * @param trailing 줄 끝에 붙일 것(작성 화면의 "추가" 버튼).
 */
@Composable
fun MediaRow(
    items: List<MediaItemUi>,
    onClick: (MediaItemUi) -> Unit,
    onRemove: ((MediaItemUi) -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        items(items, key = { it.key }) { item ->
            MediaThumbnail(
                item = item,
                onClick = { onClick(item) },
                onRemove = onRemove?.let { remove -> { remove(item) } },
                modifier = Modifier.size(THUMBNAIL_SIZE),
            )
        }
        trailing?.let { item { it() } }
    }
}

/**
 * 전체 화면 보기. 사진은 꽉 맞춰 보여 주고, 영상은 바로 재생한다. 바깥을 누르거나 ✕ 로 닫는다.
 *
 * @param item 미디어.
 * @param onDismiss 닫기.
 */
@Composable
fun MediaViewerDialog(item: MediaItemUi, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            if (item.isVideo) {
                VideoPlayer(item.source, modifier = Modifier.fillMaxSize())
            } else {
                AsyncImage(
                    model = item.source,
                    contentDescription = stringResource(R.string.media_image),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.media_viewer_close), tint = Color.White)
            }
        }
    }
}

/** ExoPlayer 로 영상 하나를 재생한다. 화면에서 사라지면 플레이어를 해제한다(해제하지 않으면 소리가 계속 난다). */
@Composable
private fun VideoPlayer(source: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player =
        remember(source) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(source)))
                prepare()
                playWhenReady = true
            }
        }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(factory = { PlayerView(it).apply { this.player = player } }, modifier = modifier)
}

private val THUMBNAIL_SIZE = 84.dp
