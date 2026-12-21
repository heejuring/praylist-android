/*
 * 파일 목적: 홈 화면 위젯 "오늘의 기도"의 내용과 그리기(Jetpack Glance).
 *
 * 이 파일이 존재하는 이유:
 *  - 앱을 열지 않고도 오늘 기도제목을 보고 체크할 수 있게 한다(기획서 "매일 습관"의 마찰 줄이기).
 *  - 데이터는 홈 화면과 같은 PrayerRepository 캐시다. 위젯이 따로 서버를 부르지 않고(그리기는 항상 캐시),
 *    새로고침은 PrayerWidgetReceiver(배치·주기)가 맡는다. 캐시 Flow 를 구독하므로 세션이 열려 있는 동안은
 *    체크·작성이 바로 반영되고, 세션이 닫힌 뒤의 변화는 WidgetSync 가 updateAll 로 다시 연다.
 *
 * 화면 구성(위에서부터): 제목 "오늘의 기도" + 진행 문구 / 오른쪽에 "체크 수 / 전체" / 기도제목 목록(체크 원 + 제목).
 *  - 고정된 기도제목이 먼저, 그다음 최신순(홈과 같은 순서). 체크한 항목은 연한 색에 취소선. 오른쪽에 개인/중보 태그.
 *  - 제목·헤더를 누르면 앱이 열리고, 체크 원을 누르면 ToggleCheckAction 이 돈다.
 *  - 로그인 전이면 안내 문구만, 기도제목이 없으면 "기도제목을 만들면…" 문구만 보인다.
 */
package com.praylist.android.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.praylist.android.MainActivity
import com.praylist.android.R
import com.praylist.android.data.prayer.Prayer
import com.praylist.android.data.prayer.PrayerCategory
import com.praylist.android.ui.theme.Faint
import com.praylist.android.ui.theme.GreenDeep
import com.praylist.android.ui.theme.InkBrown
import com.praylist.android.ui.theme.Ivory
import com.praylist.android.ui.theme.Mint
import com.praylist.android.ui.theme.PeachDeep
import com.praylist.android.ui.theme.PeachSoft
import com.praylist.android.ui.theme.Sub

/** 위젯이 그릴 상태. */
sealed interface WidgetState {
    /** 로그인 전. */
    data object LoggedOut : WidgetState

    /** 캐시가 아직 없음(첫 실행 직후 서버 응답 전). */
    data object Loading : WidgetState

    /**
     * 기도 중 목록.
     *
     * @property prayers 홈과 같은 순서의 기도제목.
     */
    data class Loaded(val prayers: List<Prayer>) : WidgetState
}

/** "오늘의 기도" 위젯. */
class PrayerWidget : GlanceAppWidget() {
    /** 크기마다 따로 그려서 폭에 맞게 글자가 줄바꿈 없이 잘리게 한다. */
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = WidgetEntryPoint.from(context)
        val repository = entryPoint.prayerRepository()
        val tokenStore = entryPoint.tokenStore()
        // 프로세스가 막 살아난 경우 메모리 캐시가 비어 있으므로 Room 에서 먼저 채운다(서버 호출 없음).
        val loggedInNow = repository.loadCache() != null
        provideContent {
            // provideGlance 는 세션당 한 번만 돌고, 이후에는 이 안의 상태가 바뀔 때만 다시 그려진다.
            // 그래서 목록·로그인 상태를 여기서 Flow 로 구독해야 체크·로그아웃이 위젯에 바로 반영된다.
            val loggedIn by tokenStore.isLoggedIn.collectAsState(initial = loggedInNow)
            val praying by repository.praying.collectAsState()
            val state =
                when {
                    !loggedIn -> WidgetState.LoggedOut
                    praying == null -> WidgetState.Loading
                    else -> WidgetState.Loaded(praying.orEmpty())
                }
            WidgetBody(state)
        }
    }
}

/** 위젯 전체. 바탕은 앱과 같은 아이보리, 모서리는 둥글게. 어디를 눌러도 앱이 열린다(체크 원 제외). */
@Composable
private fun WidgetBody(state: WidgetState) {
    Column(
        modifier =
        GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Ivory))
            .cornerRadius(20.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        when (state) {
            WidgetState.LoggedOut -> Message(LocalContext.current.getString(R.string.widget_logged_out))
            WidgetState.Loading -> Message(LocalContext.current.getString(R.string.widget_loading))
            is WidgetState.Loaded -> {
                Header(state.prayers)
                if (state.prayers.isEmpty()) {
                    Message(LocalContext.current.getString(R.string.home_progress_empty))
                } else {
                    PrayerList(state.prayers)
                }
            }
        }
    }
}

/** 제목·진행 문구와 오른쪽의 "체크 수 / 전체". */
@Composable
private fun Header(prayers: List<Prayer>) {
    val context = LocalContext.current
    val total = prayers.size
    val checked = prayers.count { it.checkedToday }
    val progress =
        when {
            total == 0 -> context.getString(R.string.home_progress_empty)
            checked == total -> context.getString(R.string.home_progress_all_done)
            else -> context.getString(R.string.home_progress, total, checked)
        }
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = context.getString(R.string.widget_label),
                style = TextStyle(color = ColorProvider(InkBrown), fontSize = 16.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            Text(text = progress, style = TextStyle(color = ColorProvider(Sub), fontSize = 12.sp), maxLines = 1)
        }
        if (total > 0) {
            Text(
                text = context.getString(R.string.widget_progress_short, checked, total),
                style = TextStyle(color = ColorProvider(GreenDeep), fontSize = 14.sp, fontWeight = FontWeight.Bold),
            )
        }
    }
}

/** 기도제목 목록. 칸을 세로로 늘리면 더 보이고, 넘치면 스크롤된다. */
@Composable
private fun PrayerList(prayers: List<Prayer>) {
    Spacer(modifier = GlanceModifier.height(8.dp))
    LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
        items(prayers, itemId = { it.id.hashCode().toLong() }) { prayer -> PrayerRow(prayer) }
    }
}

/** 한 줄: 체크 원(토글) + 제목(앱 열기) + 개인/중보 태그. */
@Composable
private fun PrayerRow(prayer: Prayer) {
    val context = LocalContext.current
    val toggle =
        actionRunCallback<ToggleCheckAction>(
            actionParametersOf(ToggleCheckAction.PRAYER_ID to prayer.id, ToggleCheckAction.CHECKED to !prayer.checkedToday),
        )
    Row(
        modifier = GlanceModifier.fillMaxWidth().height(40.dp).clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 누르는 영역을 원보다 넓게(40dp) 잡아 손가락으로 쉽게 맞춘다.
        Box(modifier = GlanceModifier.size(40.dp).clickable(toggle), contentAlignment = Alignment.Center) {
            Image(
                provider = ImageProvider(if (prayer.checkedToday) R.drawable.ic_widget_check_on else R.drawable.ic_widget_check_off),
                contentDescription = context.getString(if (prayer.checkedToday) R.string.widget_cd_uncheck else R.string.widget_cd_check),
                modifier = GlanceModifier.size(26.dp),
            )
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = prayer.title,
            style =
            if (prayer.checkedToday) {
                TextStyle(color = ColorProvider(Faint), fontSize = 14.sp, textDecoration = TextDecoration.LineThrough)
            } else {
                TextStyle(color = ColorProvider(InkBrown), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            },
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        CategoryTag(prayer.category)
    }
}

/** 개인(그린)/중보(피치) 작은 태그. 홈 카드의 태그와 같은 색 규칙(기획서 03). */
@Composable
private fun CategoryTag(category: PrayerCategory) {
    val context = LocalContext.current
    val (label, background, foreground) =
        when (category) {
            PrayerCategory.PERSONAL -> Triple(context.getString(R.string.category_personal), Mint, GreenDeep)
            PrayerCategory.INTERCESSION -> Triple(context.getString(R.string.category_intercession), PeachSoft, PeachDeep)
        }
    Box(
        modifier = GlanceModifier.background(ColorProvider(background)).cornerRadius(8.dp).padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = TextStyle(color = ColorProvider(foreground), fontSize = 11.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
        )
    }
}

/** 목록 대신 보이는 한 줄 안내(로그인 전·로딩·빈 목록). */
@Composable
private fun Message(text: String) {
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text = text, style = TextStyle(color = ColorProvider(Sub), fontSize = 13.sp), maxLines = 2)
    }
}
