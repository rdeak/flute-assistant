// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

package hr.bertlab.fluteassistant.ui.common

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import hr.bertlab.fluteassistant.R
import hr.bertlab.fluteassistant.ui.theme.ActionGo
import hr.bertlab.fluteassistant.ui.theme.FluteTheme

/**
 * The app icon of the top bar, which opens the credits on a long press. Nothing on screen says it
 * can: the credits are for grown-ups and for forks, which NOTICE asks to keep them, not a control
 * for a child, so a tap does nothing and the icon looks as it always did. A screen reader is
 * offered the long press as an action. The caller keeps whether they are open ([isOpen],
 * [onOpenChange]): the top bar and the side rail are different places on the screen, so a turn
 * between them would otherwise close the credits. Their Tune library button hands the website's tunes page's address,
 * in the app's language, to [onLibrary] (since stage 2), which opens it in the browser; their Open a tune file button
 * calls [onOpenFile], which opens Android's own file picker (after stage 2's last gate). On 2026-11-28 a tap was
 * weighed and turned down by the user: it would put the browser two taps from a child.
 */
@Composable
fun CreditsLogo(
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onLibrary: (url: String) -> Unit,
    onOpenFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val setOpen by rememberUpdatedState(onOpenChange) // the gesture below is never restarted
    val openLabel = stringResource(R.string.credits_open)
    AppLogo(
        contentDescription = stringResource(R.string.app_name),
        modifier = modifier
            .pointerInput(Unit) { detectTapGestures(onLongPress = { setOpen(true) }) }
            .semantics {
                onLongClick(label = openLabel) {
                    setOpen(true)
                    true
                }
            },
    )
    if (isOpen) Credits(onClose = { setOpen(false) }, onLibrary = onLibrary, onOpenFile = onOpenFile)
}

/**
 * The credits as a dialog (version A of the user's three, 2026-11-28, spec `2026-11-28-credits-tidy-design.md`): a
 * [CreditsCard] as wide as a tab's column, the window less [TabSide] a side, and at most [CreditsMaxWidth], the
 * upright phone's, so a tablet or a phone on its side keeps the phone's size. It scrolls on a short window. The
 * strings are read before the [Dialog]: its window has a context of its own, which the UI tests' LocaleProvider does
 * not reach.
 */
@Composable
private fun Credits(onClose: () -> Unit, onLibrary: (url: String) -> Unit, onOpenFile: () -> Unit) {
    val context = LocalContext.current
    val installed = remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    val words = creditsWords(installed)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
            CreditsCard(
                words = words,
                onClose = onClose,
                onLibrary = onLibrary,
                onOpenFile = onOpenFile,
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
    val copyright: String,
    val robot: String,
    val done: String,
    val library: String,
    val libraryUrl: String,
    val openFile: String,
)

/** The credits' words in the app's language, with [installed] as the version. */
@Composable
internal fun creditsWords(installed: String) = CreditsWords(
    name = stringResource(R.string.app_name),
    version = stringResource(R.string.credits_version, installed),
    website = stringResource(R.string.credits_website_url),
    copyright = stringResource(R.string.credits_copyright),
    robot = stringResource(R.string.credits_android_robot),
    done = stringResource(R.string.credits_done),
    library = stringResource(R.string.credits_library),
    libraryUrl = stringResource(R.string.credits_library_url),
    openFile = stringResource(R.string.credits_open_file),
)

/**
 * From the top: the logo, the name and the version; the two buttons; the small print, quiet in the muted colour (the
 * website's address, who holds the copyright, and the Android robot's attribution line: the icon modifies Google's
 * robot, which its brand guidelines allow with this line, CC BY 3.0); then OK. No privacy line and no licence (the
 * user's call on 2026-11-11): the website's footer leads to the policy. The address is plain text, never a link.
 * Tune library, since stage 2, opens the website's tunes page ([onLibrary], the page in the app's language): the one
 * way out of the app besides the microphone card's Settings, and no child's screen leads here. The credits stay open
 * under the browser. Open a tune file ([onOpenFile]) opens Android's own file picker.
 */
@Composable
internal fun CreditsCard(
    words: CreditsWords,
    onClose: () -> Unit,
    onLibrary: (url: String) -> Unit,
    onOpenFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Stage(
        verticalArrangement = Arrangement.Top,
        padding = 20.dp,
        modifier = modifier.verticalScroll(rememberScrollState()),
    ) {
        AppLogo(contentDescription = null, modifier = Modifier.size(72.dp))
        Line(words.name, MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 10.dp))
        Line(words.version, color = FluteTheme.colors.mutedText)
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(top = 20.dp).fillMaxWidth(),
        ) {
            CreditsButton("🌍", words.library, leaves = true, onClick = { onLibrary(words.libraryUrl) })
            CreditsButton("📂", words.openFile, leaves = false, onClick = onOpenFile)
        }
        SmallPrint(words, Modifier.padding(top = 22.dp))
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
 * One of the credits' two buttons: a pale chunky row (`track`, which at night is `raised`) at least
 * [CreditsButtonHeight] tall, its [emoji] in a box of its own at the start so both buttons' emoji line up, then the
 * [words] on one line, shrinking a step at a time down to [WordFloor] to fit, and, for the one that [leaves] the app
 * for the browser, a drawn ↗ at the end: 🌍 Tune library ↗ and 📂 Open a tune file, which opens Android's own file
 * picker and stays. A screen reader hears the words alone.
 */
@Composable
private fun CreditsButton(emoji: String, words: String, leaves: Boolean, onClick: () -> Unit) {
    val colors = FluteTheme.colors
    val style = MaterialTheme.typography.titleMedium
    ChunkyButton(
        onClick = onClick,
        color = colors.track,
        modifier = Modifier.fillMaxWidth().heightIn(min = CreditsButtonHeight),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 18.dp),
        ) {
            // Only the width is fixed, so both emoji line up: an emoji's line is taller than its size, and a square box clipped it.
            Box(contentAlignment = Alignment.Center, modifier = Modifier.widthIn(min = 32.dp)) { Emoji(emoji, size = 28.dp) }
            Text(
                text = words,
                style = style,
                color = colors.text,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = WordFloor.asTextSize(), maxFontSize = style.fontSize),
                modifier = Modifier.weight(1f).padding(start = 12.dp),
            )
            if (leaves) {
                Icon(
                    AppIcons.OpenOutside,
                    contentDescription = null,
                    tint = colors.text,
                    modifier = Modifier.padding(start = 8.dp).size(20.dp),
                )
            }
        }
    }
}

/** The address, the copyright and the robot's line, centred and quiet. */
@Composable
private fun SmallPrint(words: CreditsWords, modifier: Modifier) {
    val muted = FluteTheme.colors.mutedText
    val body = MaterialTheme.typography.bodyMedium
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Line(words.website, body.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp), muted)
        Line(words.copyright, body.copy(fontSize = 14.sp, lineHeight = 20.sp), muted, Modifier.padding(top = 2.dp))
        Line(words.robot, body.copy(fontSize = 13.sp, lineHeight = 18.sp), muted, Modifier.padding(top = 8.dp))
    }
}

private val CreditsButtonHeight = 60.dp

/** The credits' widest: a tab's column on the upright phone (412 dp less 20 a side). */
private val CreditsMaxWidth = 372.dp

@Composable
private fun Line(
    text: String,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = FluteTheme.colors.text,
    modifier: Modifier = Modifier,
) {
    Text(text = text, style = style, color = color, textAlign = TextAlign.Center, modifier = modifier)
}
