package chat.buccanet.android.ui.conversation

import androidx.compose.animation.core.tween
import chat.buccanet.android.ui.theme.Motion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Buccanet
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** How many rows from the oldest one held the next page is read, so it is there before the person reaches the top. */
private const val PRELOAD_ROWS = 15

/** Beyond this many rows from the newest, the jump to the newest is instant rather than animated. */
private const val ANIMATED_JUMP_ROWS = 30

/** The rows the person may scroll up before the jump button shows. */
private const val JUMP_AFTER_ROWS = 2

/**
 * The newest end of a conversation laid out bottom up. While the person reads the newest messages, a new one keeps
 * them at the bottom. While they read older ones, nothing moves: the new messages of others count on the jump button.
 * A text the person sends brings them back to the bottom.
 */
@Stable
class ListFollow(val list: LazyListState) {
    /** Messages of others that arrived while the person read older ones. */
    var unseen by mutableIntStateOf(0)

    /** The newest message last laid out, to tell what came since. */
    var newestId: String? = null

    val atBottom by derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 }

    val showJump by derivedStateOf { list.firstVisibleItemIndex > JUMP_AFTER_ROWS || unseen > 0 }

    suspend fun jumpToNewest() {
        if (list.firstVisibleItemIndex > ANIMATED_JUMP_ROWS) list.scrollToItem(0) else list.animateScrollToItem(0)
    }
}

/** Follows the newest end of [rows] as messages join it, oldest first. */
@Composable
fun rememberListFollow(list: LazyListState, rows: List<MessageRow>): ListFollow {
    val follow = remember(list) { ListFollow(list) }
    val scope = rememberCoroutineScope()
    val newest = rows.lastOrNull()?.message
    val previous = follow.newestId
    if (newest != null && newest.id != previous) {
        follow.newestId = newest.id
        val wasAtBottom = Snapshot.withoutReadObservation { follow.atBottom }
        val sentNow = newest.own && newest.seq == 0UL
        val since = rows.indexOfFirst { it.message.id == previous }
        SideEffect {
            when {
                previous == null -> Unit
                sentNow -> scope.launch { follow.jumpToNewest() }
                wasAtBottom -> follow.list.requestScrollToItem(0)
                since >= 0 -> follow.unseen += rows.drop(since + 1).count { !it.message.own }
            }
        }
    }
    LaunchedEffect(follow) {
        snapshotFlow { follow.atBottom }.collect { if (it) follow.unseen = 0 }
    }
    return follow
}

/** Reads the page before the oldest row whenever the person scrolls near it. */
@Composable
fun LoadOlderNearTop(list: LazyListState, onOlder: suspend () -> Unit) {
    LaunchedEffect(list) {
        snapshotFlow {
            val info = list.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            (info.totalItemsCount > 0 && last >= info.totalItemsCount - PRELOAD_ROWS) to info.totalItemsCount
        }.distinctUntilChanged().collect { (near, _) -> if (near) onOlder() }
    }
}

/** The button back to the newest messages, with the count of those that came while the person read older ones. */
@Composable
fun JumpToNewest(follow: ListFollow, detached: Boolean, onNewest: suspend () -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val label = if (follow.unseen > 0) {
        pluralStringResource(R.plurals.conversation_new_messages, follow.unseen, follow.unseen)
    } else {
        stringResource(R.string.conversation_jump_newest)
    }
    AnimatedVisibility(
        follow.showJump || detached,
        modifier,
        enter = fadeIn(tween(Motion.CONTEXT_MS)) + scaleIn(tween(Motion.CONTEXT_MS)),
        exit = fadeOut(tween(Motion.CONTEXT_MS)) + scaleOut(tween(Motion.CONTEXT_MS)),
    ) {
        val colors = MaterialTheme.colorScheme
        BadgedBox(
            badge = {
                if (follow.unseen > 0) {
                    Badge(containerColor = Buccanet.accents.action, contentColor = Buccanet.accents.onAction) {
                        Text(if (follow.unseen > 99) "99+" else "${follow.unseen}")
                    }
                }
            },
        ) {
            SmallFloatingActionButton(
                onClick = {
                    scope.launch {
                        if (detached) onNewest()
                        follow.jumpToNewest()
                    }
                },
                modifier = Modifier.testTag("jump-newest").semantics { contentDescription = label },
                containerColor = colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
            ) { Icon(painterResource(R.drawable.ic_arrow_down), null) }
        }
    }
}
