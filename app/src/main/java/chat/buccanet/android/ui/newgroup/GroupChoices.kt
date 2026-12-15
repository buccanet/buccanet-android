package chat.buccanet.android.ui.newgroup

import chat.buccanet.android.ui.roominfo.settingsEdit
import uniffi.buccanet_ffi.GroupDraft
import uniffi.buccanet_ffi.RoomPolicy
import uniffi.buccanet_ffi.SettingsEdit

/** The steps of making a group, in the order the person goes through them. */
enum class GroupStep { PEOPLE, DETAILS, SETTINGS }

/**
 * What the person chose so far for a new group. Every step reads and changes the same choices, so going back to a
 * step finds them as they were left. The photo lives apart, as bytes the screen holds.
 */
data class GroupChoices(
    val step: GroupStep = GroupStep.PEOPLE,
    /** The persons invited, by person id, in the order they were chosen. */
    val people: List<String> = emptyList(),
    val title: String = "",
    val description: String = "",
    val approval: Boolean = true,
    val adminsOnly: Boolean = false,
    val disappearingSecs: UInt = 0u,
    val shareHistory: Boolean = true,
) {
    /** The step before this one, or null on the first. */
    val previous: GroupStep? get() = GroupStep.entries.getOrNull(step.ordinal - 1)

    /** The step after this one, or null on the last, where the group is made. */
    val next: GroupStep? get() = GroupStep.entries.getOrNull(step.ordinal + 1)

    /** Whether the person may leave this step forward: the details need a name. */
    val ready: Boolean get() = step != GroupStep.DETAILS || title.isNotBlank()

    /** Chooses a person not chosen yet, or takes back one already chosen. */
    fun toggled(personId: String): GroupChoices =
        copy(people = if (personId in people) people - personId else people + personId)

    /** Takes a change of the settings controls, which carry only the setting they change. */
    fun withSettings(edit: SettingsEdit): GroupChoices = copy(
        adminsOnly = edit.adminsOnly ?: adminsOnly,
        disappearingSecs = edit.disappearingSecs ?: disappearingSecs,
        shareHistory = edit.shareHistory ?: shareHistory,
    )

    /**
     * The group to make. Settings left as a new room has them stay out, so the room starts without lines saying they
     * changed.
     */
    fun draft(policy: RoomPolicy, photo: ByteArray): GroupDraft = GroupDraft(
        title = title.trim(),
        description = description.trim().ifEmpty { null },
        photo = photo,
        policy = policy.copy(approval = approval),
        settings = settingsEdit(
            adminsOnly = adminsOnly.takeIf { it },
            disappearingSecs = disappearingSecs.takeIf { it > 0u },
            shareHistory = shareHistory.takeIf { !it },
        ),
        persons = people,
    )
}
