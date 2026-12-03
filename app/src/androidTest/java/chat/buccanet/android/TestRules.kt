package chat.buccanet.android

import android.Manifest
import android.os.Build
import androidx.test.rule.GrantPermissionRule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule

/**
 * The app asks for the notification permission once its device is ready. Granting it before the
 * activity starts keeps the system dialog away from the screens the tests drive.
 */
fun notificationsAllowed(): TestRule =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        RuleChain.emptyRuleChain()
    }
