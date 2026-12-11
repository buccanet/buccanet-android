package chat.buccanet.android.ui.rooms

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.ChatList

/** What the chips row leads to: a filter, a new list, and the editing of one. */
class ChipActions(val onFilter: (RoomFilter) -> Unit, val onNewList: () -> Unit, val onEditList: (ChatList) -> Unit)

/**
 * The filters under the search field: All, Unread, Groups, then each list the person made, and New list. A long press
 * on a list renames or deletes it. The chosen filter is filled; switching reads nothing from the network.
 */
@Composable
fun FilterChips(lists: List<ChatList>, chosen: RoomFilter, actions: ChipActions) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.L, vertical = Spacing.XS)
            .testTag("room-filters"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Chip(stringResource(R.string.filter_all), chosen == RoomFilter.All, "filter-all") {
            actions.onFilter(RoomFilter.All)
        }
        Chip(stringResource(R.string.filter_unread), chosen == RoomFilter.Unread, "filter-unread") {
            actions.onFilter(RoomFilter.Unread)
        }
        Chip(stringResource(R.string.filter_groups), chosen == RoomFilter.Groups, "filter-groups") {
            actions.onFilter(RoomFilter.Groups)
        }
        lists.forEach { list -> ListChip(list, chosen == RoomFilter.InList(list.id), actions) }
        AssistChip(
            onClick = actions.onNewList,
            label = { Text(stringResource(R.string.lists_new)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_add), null) },
            modifier = Modifier.testTag("filter-new-list"),
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    FilterChip(selected, onClick, { Text(label) }, Modifier.testTag(tag))
}

/** A list's chip: a tap filters by it, a long press opens its rename and delete. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListChip(list: ChatList, selected: Boolean, actions: ChipActions) {
    val edit = stringResource(R.string.lists_edit_title)
    Box(
        Modifier.semantics {
            onLongClick(edit) {
                actions.onEditList(list)
                true
            }
        }.testTag("filter-list"),
    ) {
        FilterChip(
            selected,
            onClick = { actions.onFilter(RoomFilter.InList(list.id)) },
            label = {
                Text(
                    list.name,
                    Modifier.combinedClickable(
                        onClick = { actions.onFilter(RoomFilter.InList(list.id)) },
                        onLongClick = { actions.onEditList(list) },
                    ),
                )
            },
        )
    }
}
