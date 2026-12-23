// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.FluteTheme
import hr.bertlab.fluteassistant.ui.theme.InkOnFill

/**
 * The app icon of the top bar: a tap asks for help ([onHelp], the open tab's tour, since 2026-12-23, the user's pick; its "?"
 * badge says so), and a long press opens the credits. Nothing on screen says the second: the credits are for grown-ups and
 * for forks, which NOTICE asks to keep them, not a control for a child. A screen reader hears a button, "Help", and is
 * offered the long press as an action. The caller keeps whether they are open ([isOpen],
 * [onOpenChange]): the top bar and the side rail are different places on the screen, so a turn
 * between them would otherwise close the credits. On 2026-11-28 a tap was weighed and turned down by the user: it would
 * put the browser two taps from a child. A tap on the website's address hands its home page, in the app's language, to
 * [onWebsite], or, by default, opens it in the browser (the user's ask, 2026-11-28; not logged). The Tune library and
 * Open a tune file buttons they held from stage 2 went on 2026-12-11: the flute's Load drawer has both ways now.
 */
@Composable
fun CreditsLogo(
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onHelp: () -> Unit = {},
    onWebsite: ((url: String) -> Unit)? = null,
) {
    val setOpen by rememberUpdatedState(onOpenChange) // the gesture below is never restarted
    val help by rememberUpdatedState(onHelp)
    val name = stringResource(R.string.tour_open)
    val openLabel = stringResource(R.string.credits_open)
    Box(
        modifier
            .tourTarget(TourTarget.LOGO)
            .pointerInput(Unit) { detectTapGestures(onLongPress = { setOpen(true) }, onTap = { help() }) }
            .semantics(mergeDescendants = true) {
                contentDescription = name
                role = Role.Button
                onClick {
                    help()
                    true
                }
                onLongClick(label = openLabel) {
                    setOpen(true)
                    true
                }
            },
    ) {
        AppLogo(contentDescription = null, Modifier.matchParentSize())
        HelpBadge(Modifier.align(Alignment.TopEnd).offset(x = BadgeOut, y = -BadgeOut))
    }
    if (isOpen) Credits(onClose = { setOpen(false) }, onWebsite = onWebsite)
}

/** The "?" on the robot's corner, in dp at every text size and silent: the robot says "Help" itself. */
@Composable
private fun HelpBadge(modifier: Modifier) {
    Box(
        modifier.size(21.dp).background(HelpYellow, CircleShape).border(2.5.dp, InkOnFill, CircleShape).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "?",
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.dp.asTextSize(), lineHeight = 14.dp.asTextSize(), fontWeight = FontWeight.Black, color = InkOnFill,
            ),
        )
    }
}

/** How far the badge hangs over the robot's corner. */
private val BadgeOut = 6.dp

/** The yellow of the tour's ring and of the badge that begins it. */
val HelpYellow = Color(0xFFFFD33D)

/**
 * The credits as a dialog (version A of the user's three, 2026-11-28, spec `2026-11-28-credits-tidy-design.md`): a
 * [CreditsCard] as wide as a tab's column, the window less [TabSide] a side, and at most [CreditsMaxWidth], the
 * upright phone's, so a tablet or a phone on its side keeps the phone's size. It scrolls on a short window. The
 * strings are read before the [Dialog]: its window has a context of its own, which the UI tests' LocaleProvider does
 * not reach.
 */
@Composable
private fun Credits(
    onClose: () -> Unit,
    onWebsite: ((url: String) -> Unit)?,
) {
    val context = LocalContext.current
    val installed = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    val words = creditsWords(installed)
    val openWebsite: (String) -> Unit = onWebsite ?: { url -> context.openInBrowser(url) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
            CreditsCard(
                words = words,
                onClose = onClose,
                onWebsite = openWebsite,
                modifier = Modifier.padding(horizontal = TabSide).widthIn(max = CreditsMaxWidth).fillMaxWidth(),
            )
        }
    }
}

/** The credits' words, read where the caller's locale is (see [Credits]). */
internal data class CreditsWords(
    val name: String,
    val version: String,
    val website: String,
    val websiteUrl: String,
    val copyright: String,
    val robot: String,
    val flute: String,
    val done: String,
)

/** The credits' words in the app's language, with [installed] as the version. */
@Composable
internal fun creditsWords(installed: String) = CreditsWords(
    name = stringResource(R.string.app_name),
    version = stringResource(R.string.credits_version, installed),
    website = stringResource(R.string.credits_website_url),
    websiteUrl = stringResource(R.string.credits_website_link),
    copyright = stringResource(R.string.credits_copyright),
    robot = stringResource(R.string.credits_android_robot),
    flute = stringResource(R.string.credits_flute_sound),
    done = stringResource(R.string.credits_done),
)

/**
 * From the top: the logo, the name and the version; the small print, quiet in the muted color (the
 * website's address, who holds the copyright, the Android robot's attribution line: the icon modifies Google's
 * robot, which its brand guidelines allow with this line, CC BY 3.0, and since 2026-11-30 the flute's: its sound is
 * the flute of the soundfont MuseScore General, MIT, whose makers the line names; the license's own text is not on a
 * screen but in the app, `assets/flute/LICENSE.txt`); then OK. No privacy line and no license (the
 * user's call on 2026-11-11): the website's footer leads to the policy. The address is a link since 2026-11-28 (the
 * user's ask; plain text before): a tap hands the home page in the app's language to [onWebsite]. The credits stay open
 * under the browser. The two buttons over the small print (🌍 Tune library ↗ and 📂 Open a tune file, from stage 2) went
 * on 2026-12-11 to the flute's Load drawer.
 */
@Composable
internal fun CreditsCard(
    words: CreditsWords,
    onClose: () -> Unit,
    onWebsite: (url: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Stage(
        verticalArrangement = Arrangement.Top,
        padding = 20.dp,
        modifier = modifier.verticalScroll(rememberScrollState()),
    ) {
        AppLogo(contentDescription = null, modifier = Modifier.size(72.dp))
        Line(words.name, Modifier.padding(top = 10.dp), MaterialTheme.typography.titleLarge)
        Line(words.version, color = FluteTheme.colors.mutedText)
        SmallPrint(words, onWebsite, Modifier.padding(top = 20.dp))
        BigActionButton(
            icon = AppIcons.Done,
            text = words.done,
            color = ActionGo,
            onClick = onClose,
            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
        )
    }
}

/**
 * The address, the copyright, the robot's line and the flute's, centered and quiet. The address is a link (since 2026-11-28): in the
 * text color and underlined, and 48 dp tall to tap (14 dp over and under its line). A tap hands the home page to
 * [onWebsite].
 */
@Composable
private fun SmallPrint(words: CreditsWords, onWebsite: (url: String) -> Unit, modifier: Modifier) {
    val colors = FluteTheme.colors
    val body = MaterialTheme.typography.bodyMedium
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Line(
            words.website,
            style = body.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                textDecoration = TextDecoration.Underline,
            ),
            color = colors.text,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button) { onWebsite(words.websiteUrl) }
                .padding(horizontal = 12.dp, vertical = 14.dp),
        )
        Line(words.copyright, style = body.copy(fontSize = 14.sp, lineHeight = 20.sp), color = colors.mutedText)
        Line(words.robot, Modifier.padding(top = 8.dp), body.copy(fontSize = 13.sp, lineHeight = 18.sp), colors.mutedText)
        Line(words.flute, Modifier.padding(top = 8.dp), body.copy(fontSize = 13.sp, lineHeight = 18.sp), colors.mutedText)
    }
}

/** The credits' widest: a tab's column on the upright phone (412 dp less 20 a side). */
private val CreditsMaxWidth = 372.dp

@Composable
private fun Line(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = FluteTheme.colors.text,
) {
    Text(text = text, style = style, color = color, textAlign = TextAlign.Center, modifier = modifier)
}
