/*
 * 파일 목적: 앱의 최상위 화면. 로그인 상태에 따라 로그인 화면과 메인 화면(하단 탭 4개 + ➕) 중 하나를 보여 준다.
 *
 * 이 파일이 존재하는 이유:
 *  - 로그인 여부는 TokenStore 한곳에서만 정한다. 이 화면은 그 값을 구독할 뿐이라, 로그인·로그아웃·
 *    재발급 실패 어디서 토큰이 바뀌어도 화면이 자동으로 맞춰진다.
 *  - 기획서 03 "화면 구조": 하단 탭 홈·친구·응답·마이 + 가운데 ➕ 작성. 상세·작성은 탭 위에 쌓이는 전체 화면.
 */
package com.praylist.android.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.praylist.android.R
import com.praylist.android.data.friend.FeedItem
import com.praylist.android.data.friend.UserSummary
import com.praylist.android.data.notification.NotificationItem
import com.praylist.android.data.notification.NotificationKind
import com.praylist.android.notification.AppNotifications
import com.praylist.android.ui.answered.AnsweredRoute
import com.praylist.android.ui.friends.FriendPrayerRoute
import com.praylist.android.ui.friends.FriendProfileRoute
import com.praylist.android.ui.friends.FriendsRoute
import com.praylist.android.ui.home.HomeRoute
import com.praylist.android.ui.login.LoginRoute
import com.praylist.android.ui.my.BlockedUsersRoute
import com.praylist.android.ui.my.MyRoute
import com.praylist.android.ui.notifications.NotificationsRoute
import com.praylist.android.ui.prayer.PrayerDetailRoute
import com.praylist.android.ui.prayer.PrayerEditorRoute
import kotlinx.serialization.Serializable

/** 홈(오늘의 기도) 탭 경로. */
@Serializable
object HomeDestination

/** 친구 탭 경로(Sprint 3 전까지 안내 화면). */
@Serializable
object FriendsDestination

/** 응답 보관함 탭 경로. */
@Serializable
object AnsweredDestination

/** 마이 탭 경로. */
@Serializable
object MyDestination

/**
 * 기도제목 상세 화면 경로.
 *
 * @property prayerId 보여 줄 기도제목 UUID. PrayerDetailViewModel 이 SavedStateHandle 에서 꺼낸다.
 */
@Serializable
data class PrayerDetailDestination(val prayerId: String)

/**
 * 기도제목 작성·편집 화면 경로.
 *
 * @property prayerId 편집할 기도제목. null 이면 새로 작성.
 */
@Serializable
data class PrayerEditorDestination(val prayerId: String? = null)

/**
 * 친구 기도제목 상세(피드에서 탭). 읽기 전용 + "함께 기도하기".
 *
 * @property prayerId 친구의 기도제목.
 * @property ownerId 주인 사용자 ID(신고·차단에 쓴다).
 * @property ownerHandle 주인 @아이디(서버 상세 응답엔 주인이 없어서 피드에서 넘긴다).
 * @property ownerDisplayName 주인 닉네임.
 */
@Serializable
data class FriendPrayerDestination(val prayerId: String, val ownerId: String, val ownerHandle: String, val ownerDisplayName: String)

/**
 * 친구 프로필: 그 친구의 공개 기도제목만 모아 본다.
 *
 * @property userId 친구 사용자 ID.
 * @property handle 친구 @아이디(제목에 바로 쓰려고 넘긴다).
 * @property displayName 친구 닉네임.
 */
@Serializable
data class FriendProfileDestination(val userId: String, val handle: String, val displayName: String)

/** 알림 화면(홈의 🔔). */
@Serializable
object NotificationsDestination

/** 차단 목록(마이). */
@Serializable
object BlockedUsersDestination

/**
 * 앱 최상위 Composable. MainActivity가 테마 안에서 띄운다.
 *
 * @param openNotifications 알림창을 탭해 열렸을 때 true 가 되는 상태. 소비하면 false 로 되돌린다.
 * @param viewModel 로그인 상태.
 */
@Composable
fun PraylistApp(
    openNotifications: MutableState<Boolean> = remember { mutableStateOf(false) },
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    val inviteHandle by viewModel.inviteHandle.collectAsStateWithLifecycle()
    when (isLoggedIn) {
        true -> MainScaffold(onLogout = viewModel::logout, openNotifications = openNotifications, inviteHandle = inviteHandle)
        false -> LoginRoute()
        // 첫 읽기 전: 시작 화면과 같은 아이보리만 칠한다.
        null -> Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    }
}

/** 하단 탭 하나의 정의. */
private data class Tab(val destination: Any, val icon: ImageVector, val labelRes: Int)

private val tabs =
    listOf(
        Tab(HomeDestination, Icons.Filled.Home, R.string.tab_home),
        Tab(FriendsDestination, Icons.Filled.Favorite, R.string.tab_friends),
        Tab(AnsweredDestination, Icons.Filled.CheckCircle, R.string.tab_answered),
        Tab(MyDestination, Icons.Filled.Person, R.string.tab_my),
    )

/** 로그인한 뒤의 화면: 탭 4개 + 가운데 ➕. 로그아웃하면 이 NavHost가 통째로 사라져 이동 기록도 함께 지워진다. */
@Composable
private fun MainScaffold(onLogout: () -> Unit, openNotifications: MutableState<Boolean>, inviteHandle: String?) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val onTab = tabs.any { tab -> backStack?.destination?.hasRoute(tab.destination::class) == true }
    // 마이 탭은 기도제목을 쓰는 곳이 아니라 ➕ 를 숨긴다(메뉴 마지막 줄을 가리기도 했다).
    val onMyTab = backStack?.destination?.hasRoute(MyDestination::class) == true
    // Android 13+ 는 알림 권한을 사용자가 허락해야 리마인더·소식 알림이 뜬다. 리마인더는 기본으로 켜져 있어서
    // 설정 화면에서 토글을 건드리지 않으면 권한을 물어볼 기회가 없었다(에뮬레이터 테스트에서 발견). 메인 화면이 처음
    // 뜰 때 한 번 묻는다. 거절하면 시스템이 알아서 더 묻지 않으며, 마이 › 알림 설정에서 다시 켤 때 또 묻는다.
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AppNotifications.canPost(context)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // 소식 알림을 탭해 앱이 열렸으면 알림 화면으로 간다(한 번만).
    LaunchedEffect(openNotifications.value) {
        if (openNotifications.value) {
            openNotifications.value = false
            navController.navigate(NotificationsDestination) { launchSingleTop = true }
        }
    }
    // 초대 링크로 열렸으면 친구 탭으로 간다. 초대한 사람 찾기는 FriendsRoute 가 이어서 한다.
    LaunchedEffect(inviteHandle) { if (inviteHandle != null) openFriendsTab(navController) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { if (onTab) BottomTabs(navController) },
        floatingActionButton = {
            if (onTab && !onMyTab) {
                FloatingActionButton(
                    onClick = { navController.navigate(PrayerEditorDestination()) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_new_prayer))
                }
            }
        },
    ) { innerPadding -> MainNavGraph(navController, onLogout, Modifier.padding(innerPadding)) }
}

/**
 * 메인 화면들의 경로 표. [MainScaffold] 가 길어져 떼어 냈다.
 *
 * @param navController 내비게이션.
 * @param onLogout 마이 › 로그아웃.
 * @param modifier Scaffold 안쪽 여백.
 */
@Composable
private fun MainNavGraph(navController: NavHostController, onLogout: () -> Unit, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = HomeDestination, modifier = modifier) {
        composable<HomeDestination> {
            HomeRoute(
                onPrayerClick = { id -> navController.navigate(PrayerDetailDestination(id)) },
                onFriendPrayerClick = { item -> openFriendPrayer(navController, item) },
                onOwnerClick = { user -> openFriendProfile(navController, user) },
                onNotificationsClick = { navController.navigate(NotificationsDestination) },
            )
        }
        composable<NotificationsDestination> {
            NotificationsRoute(
                onBack = { navController.popBackStack() },
                onItemClick = { item -> openNotificationTarget(navController, item) },
            )
        }
        composable<BlockedUsersDestination> { BlockedUsersRoute(onBack = { navController.popBackStack() }) }
        composable<FriendsDestination> {
            FriendsRoute(
                onPrayerClick = { item -> openFriendPrayer(navController, item) },
                onProfileClick = { user -> openFriendProfile(navController, user) },
            )
        }
        composable<FriendPrayerDestination> {
            FriendPrayerRoute(
                onBack = { navController.popBackStack() },
                onProfileClick = { user -> openFriendProfile(navController, user) },
            )
        }
        composable<FriendProfileDestination> {
            FriendProfileRoute(
                onBack = { navController.popBackStack() },
                onPrayerClick = { item -> openFriendPrayer(navController, item) },
                onProfileClick = { user -> openFriendProfile(navController, user) },
            )
        }
        composable<AnsweredDestination> {
            AnsweredRoute(onPrayerClick = { id -> navController.navigate(PrayerDetailDestination(id)) })
        }
        composable<MyDestination> {
            MyRoute(onLogout = onLogout, onBlockedUsers = { navController.navigate(BlockedUsersDestination) })
        }
        composable<PrayerDetailDestination> {
            PrayerDetailRoute(
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(PrayerEditorDestination(id)) },
                onProfileClick = { user -> openFriendProfile(navController, user) },
            )
        }
        composable<PrayerEditorDestination> {
            PrayerEditorRoute(onClose = { navController.popBackStack() })
        }
    }
}

/**
 * 친구 기도제목 상세로 간다. 홈의 친구 카드와 친구 탭 피드 카드가 같이 쓴다.
 *
 * @param navController 내비게이션.
 * @param item 누른 피드 항목.
 */
private fun openFriendPrayer(navController: NavHostController, item: FeedItem) {
    navController.navigate(FriendPrayerDestination(item.prayer.id, item.owner.id, item.owner.handle, item.owner.displayName))
}

/**
 * 친구 프로필로 간다. id 가 비어 있으면(서버가 ownerId 를 주기 전 캐시) 가지 않는다.
 *
 * @param navController 내비게이션.
 * @param user 친구.
 */
private fun openFriendProfile(navController: NavHostController, user: UserSummary) {
    if (user.id.isBlank()) return
    navController.navigate(FriendProfileDestination(user.id, user.handle, user.displayName))
}

/**
 * 알림 항목을 탭했을 때 갈 곳.
 *  - 기도제목이 딸린 알림(함께 기도·응답·댓글): 내 기도제목 상세. prayed/comment 는 내 기도제목, answered 는 원본이라
 *    내 것이 아닐 수 있지만 서버가 prayerId 로 내 복사본 대신 원본을 주므로, 보기 권한이 없으면 상세가 "찾을 수 없음"으로 돌아온다.
 *  - 친구 신청·수락: 친구 탭.
 */
private fun openNotificationTarget(navController: NavHostController, item: NotificationItem) {
    val prayerId = item.prayerId
    when {
        item.kind == NotificationKind.FRIEND_REQUEST || item.kind == NotificationKind.FRIEND_ACCEPTED ->
            openFriendsTab(navController)
        prayerId != null -> navController.navigate(PrayerDetailDestination(prayerId))
    }
}

/** 친구 탭으로 옮겨 간다(하단 탭을 누른 것과 같다). 친구 알림과 초대 링크가 쓴다. */
private fun openFriendsTab(navController: NavHostController) {
    navController.navigate(FriendsDestination) {
        popUpTo(HomeDestination) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** 하단 탭 바. 현재 탭은 그린으로 강조한다(기획서 12). */
@Composable
private fun BottomTabs(navController: NavHostController) {
    val backStack by navController.currentBackStackEntryAsState()
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        tabs.forEach { tab ->
            val selected = backStack?.destination?.hasRoute(tab.destination::class) == true
            NavigationBarItem(
                selected = selected,
                onClick = {
                    navController.navigate(tab.destination) {
                        // 탭 간 이동은 뒤로 가기 스택을 쌓지 않고, 각 탭의 상태(스크롤 등)를 보존한다.
                        popUpTo(HomeDestination) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.labelRes)) },
                colors =
                NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}
