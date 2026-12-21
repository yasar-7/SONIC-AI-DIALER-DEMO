package com.example.sonicdialer.ui.screens

import android.provider.CallLog
import android.telephony.PhoneNumberUtils as AndroidPhoneNumberUtils
import android.text.format.DateUtils
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextInputService
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sonicdialer.data.local.ContactPreferenceEntity
import com.example.sonicdialer.data.model.CallLogItem
import com.example.sonicdialer.data.model.ContactItem
import com.example.sonicdialer.data.model.SimAccountInfo
import com.example.sonicdialer.data.model.SonicSettings
import com.example.sonicdialer.data.model.T9MatchResult
import com.example.sonicdialer.telecom.SystemTelephonyHelper
import com.example.sonicdialer.theme.DialPadWallpaperPlacement
import com.example.sonicdialer.theme.DialpadShapeStyle
import com.example.sonicdialer.theme.TextElementId
import com.example.sonicdialer.theme.ThemeTargetScreen
import com.example.sonicdialer.ui.components.AddEditContactDialog
import com.example.sonicdialer.ui.components.ColorContrastMath
import com.example.sonicdialer.ui.components.ContactAvatar
import com.example.sonicdialer.ui.components.LiquidGlassSurface
import com.example.sonicdialer.ui.components.SimSelectionDialog
import com.example.sonicdialer.ui.components.ThemeBackgroundImageLayer
import com.example.ui.theme.LocalSonicColors
import com.example.ui.theme.toFontFamily
import java.util.Locale

private data class DialKey(
  val digit: String,
  val letters: String
)

private val DIAL_KEYS = listOf(
  listOf(DialKey("1", "VM"), DialKey("2", "ABC"), DialKey("3", "DEF")),
  listOf(DialKey("4", "GHI"), DialKey("5", "JKL"), DialKey("6", "MNO")),
  listOf(DialKey("7", "PQRS"), DialKey("8", "TUV"), DialKey("9", "WXYZ")),
  listOf(DialKey("*", ""), DialKey("0", "+"), DialKey("#", ""))
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialerScreen(
  dialedDigits: String,
  contacts: List<ContactItem>,
  t9Matches: List<T9MatchResult>,
  contactPreferences: List<ContactPreferenceEntity>,
  sims: List<SimAccountInfo>,
  selectedSimSlot: Int?,
  settings: SonicSettings,
  onAppendDigit: (String) -> Unit,
  onDeleteDigit: () -> Unit,
  onClearDigits: () -> Unit,
  onSelectNumber: (String) -> Unit,
  onCycleSim: () -> Unit,
  onPlaceCall: (String, Int?, Boolean, (List<SimAccountInfo>) -> Unit) -> Unit,
  onSpeedDial: (Int) -> Boolean,
  onSaveContact: (String, List<String>) -> Unit,
  recentCalls: List<CallLogItem> = emptyList(),
  onLongPressCustomize: ((ThemeTargetScreen, String?) -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val view = LocalView.current
  val clipboardManager = LocalClipboardManager.current
  val sonic = LocalSonicColors.current
  val favorites = remember(contacts) { contacts.filter { it.isStarred } }
  val speedDialMap = remember(contactPreferences) {
    contactPreferences.mapNotNull { p -> p.speedDialDigit?.let { it to p } }.toMap()
  }

  var simChooserForNumber by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
  var showAddContactDialog by remember { mutableStateOf(false) }

  var numberFieldValue by remember {
    mutableStateOf(TextFieldValue(dialedDigits, TextRange(dialedDigits.length)))
  }

  LaunchedEffect(dialedDigits) {
    if (numberFieldValue.text != dialedDigits) {
      val clamped = numberFieldValue.selection.start.coerceIn(0, dialedDigits.length)
      val nextCursor = if (dialedDigits.length > numberFieldValue.text.length &&
        dialedDigits.startsWith(numberFieldValue.text)
      ) {
        dialedDigits.length
      } else {
        clamped
      }
      numberFieldValue = TextFieldValue(dialedDigits, TextRange(nextCursor))
    }
  }

  val insertAtCursor: (String) -> Unit = { token ->
    val currentText = numberFieldValue.text
    val start = numberFieldValue.selection.min.coerceIn(0, currentText.length)
    val end = numberFieldValue.selection.max.coerceIn(0, currentText.length)
    if (start == currentText.length && end == currentText.length) {
      numberFieldValue = TextFieldValue(currentText + token, TextRange(currentText.length + token.length))
      onAppendDigit(token)
    } else {
      val updated = currentText.substring(0, start) + token + currentText.substring(end)
      val nextCursor = start + token.length
      numberFieldValue = TextFieldValue(updated, TextRange(nextCursor))
      onSelectNumber(updated)
    }
  }

  val deleteAtCursor: () -> Unit = {
    val currentText = numberFieldValue.text
    val start = numberFieldValue.selection.min.coerceIn(0, currentText.length)
    val end = numberFieldValue.selection.max.coerceIn(0, currentText.length)
    when {
      start != end -> {
        val updated = currentText.removeRange(start, end)
        numberFieldValue = TextFieldValue(updated, TextRange(start))
        onSelectNumber(updated)
      }
      start == currentText.length && currentText.isNotEmpty() -> {
        numberFieldValue = TextFieldValue(currentText.dropLast(1), TextRange(currentText.length - 1))
        onDeleteDigit()
      }
      start > 0 -> {
        val updated = currentText.removeRange(start - 1, start)
        numberFieldValue = TextFieldValue(updated, TextRange(start - 1))
        onSelectNumber(updated)
      }
    }
  }

  val clearAllDigits: () -> Unit = {
    numberFieldValue = TextFieldValue("", TextRange.Zero)
    onClearDigits()
  }

  val resolvedDialPad = remember(sonic.themeConfig) {
    sonic.themeConfig.resolveForScreen(ThemeTargetScreen.DIAL_PAD)
  }
  val dpDesign = sonic.themeConfig.dialPadDesign
  val dpWallpaper = dpDesign.wallpaper ?: resolvedDialPad.bgImage

  Box(modifier = modifier.fillMaxSize()) {
    if (dpWallpaper != null && dpDesign.wallpaperPlacement == DialPadWallpaperPlacement.FULL_SCREEN) {
      ThemeBackgroundImageLayer(
        transform = dpWallpaper,
        lowRamMode = settings.lowRamMode
      )
      if (dpDesign.amoledDarken > 0.01f) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = dpDesign.amoledDarken))
        )
      }
    }
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
    // Top section: either Favourite Quick Strip (when idle) or T9 Live Contact Suggestions
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .widthIn(max = 560.dp)
    ) {
      if (dialedDigits.isEmpty()) {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          contentPadding = PaddingValues(top = 4.dp, bottom = 8.dp)
        ) {
          if (favorites.isNotEmpty() && settings.dialpadShowFavouritesStrip) {
            item(key = "favourites_header") {
              Text(
                text = "Favourites",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
              )
              LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 8.dp, bottom = 8.dp)
              ) {
                items(favorites, key = { it.id }) { contact ->
                  FavouriteQuickTile(
                    contact = contact,
                    showPhoto = settings.showContactPhotosInDialpad,
                    onCall = {
                      if (contact.primaryNumber.isNotEmpty()) {
                        onPlaceCall(contact.primaryNumber, null, false) {
                          simChooserForNumber = contact.primaryNumber to false
                        }
                      }
                    },
                    onMessage = {
                      if (contact.primaryNumber.isNotEmpty()) {
                        SystemTelephonyHelper.openSmsApp(context, contact.primaryNumber)
                      }
                    }
                  )
                }
              }
            }
          }

          if (recentCalls.isNotEmpty() && settings.dialpadShowRecentCalls) {
            item(key = "recent_calls_header") {
              Text(
                text = "Recent Calls",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
              )
            }
            items(recentCalls, key = { it.id }) { callItem ->
              DialerRecentCallRow(
                item = callItem,
                settings = settings,
                onTapRow = {
                  if (SystemTelephonyHelper.isCallableNumber(callItem.number)) {
                    onPlaceCall(callItem.number, null, false) {
                      simChooserForNumber = callItem.number to false
                    }
                  }
                },
                onLongPressRow = {
                  if (SystemTelephonyHelper.isCallableNumber(callItem.number)) {
                    onSelectNumber(callItem.number)
                  }
                },
                onDirectCall = {
                  if (SystemTelephonyHelper.isCallableNumber(callItem.number)) {
                    onPlaceCall(callItem.number, null, false) {
                      simChooserForNumber = callItem.number to false
                    }
                  }
                }
              )
            }
          } else if (favorites.isEmpty() || (!settings.dialpadShowFavouritesStrip && !settings.dialpadShowRecentCalls)) {
            item(key = "empty_prompt") {
              Box(
                modifier = Modifier
                  .fillParentMaxSize()
                  .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = "Tap digits to dial or use T9 smart search",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center
                )
              }
            }
          }
        }
      } else {
        Column(modifier = Modifier.fillMaxSize()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = if (t9Matches.isEmpty()) "No matching contacts" else "${t9Matches.size} suggestions",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                  .clickable { showAddContactDialog = true }
                  .testTag("add_to_contacts_chip")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(Icons.Default.PersonAdd, contentDescription = "Add contact", modifier = Modifier.size(15.dp))
                  Text("Add Contact", style = MaterialTheme.typography.labelSmall)
                }
              }
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.clickable { SystemTelephonyHelper.openSmsApp(context, dialedDigits) }
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Message", modifier = Modifier.size(15.dp))
                  Text("SMS", style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          }

          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            items(t9Matches, key = { "${it.contact.id}_${it.matchedNumber}" }) { match ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { onSelectNumber(match.matchedNumber) }
                  .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                ContactAvatar(
                  name = match.contact.displayName,
                  photoUri = match.contact.photoUri,
                  size = 40.dp,
                  customPhoto = match.contact.customPhoto,
                  showPhoto = settings.showContactPhotosInDialpad
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = match.contact.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = match.matchedNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = settings.numberFont.toFontFamily(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
                IconButton(
                  onClick = {
                    onPlaceCall(match.matchedNumber, null, false) {
                      simChooserForNumber = match.matchedNumber to false
                    }
                  }
                ) {
                  Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Call ${match.contact.displayName}",
                    tint = sonic.callGreen
                  )
                }
              }
            }
          }
        }
      }
    }

    // Dialed digits readout (supports tapping anywhere to position cursor for middle edits) + SIM badge
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 520.dp)
        .padding(top = 4.dp, bottom = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (sims.size > 1) {
          val activeSim = selectedSimSlot?.let { slot -> sims.firstOrNull { it.slotIndex == slot } }
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
              .clickable { onCycleSim() }
              .testTag("sim_selector_pill")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Default.SimCard,
                contentDescription = "Select SIM",
                tint = activeSim?.let { Color(it.colorArgb) } ?: MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
              )
              Text(
                text = activeSim?.displayName ?: "SIM: Auto (${settings.dualSimMode.label})",
                style = MaterialTheme.typography.labelSmall
              )
            }
          }
        }
      }

      Spacer(Modifier.height(4.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = {
            val clipText = clipboardManager.getText()?.text.orEmpty()
              .filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
            if (clipText.isNotEmpty()) {
              insertAtCursor(clipText)
            }
          },
          modifier = Modifier
            .size(48.dp)
            .testTag("paste_number_button")
        ) {
          Icon(
            imageVector = Icons.Default.ContentPaste,
            contentDescription = "Paste phone number",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
        }

        Box(
          modifier = Modifier.weight(1f),
          contentAlignment = Alignment.Center
        ) {
          @Suppress("DEPRECATION")
          CompositionLocalProvider(LocalTextInputService provides null) {
            BasicTextField(
              value = numberFieldValue,
              onValueChange = { next ->
                val filtered = next.text.filter {
                  it.isDigit() || it == '+' || it == '*' || it == '#' || it == ',' || it == ';'
                }
                val safeStart = next.selection.start.coerceIn(0, filtered.length)
                val safeEnd = next.selection.end.coerceIn(0, filtered.length)
                numberFieldValue = TextFieldValue(filtered, TextRange(safeStart, safeEnd))
                if (filtered != dialedDigits) {
                  onSelectNumber(filtered)
                }
              },
              singleLine = true,
              cursorBrush = SolidColor(sonic.callGreen),
              textStyle = MaterialTheme.typography.displayLarge.copy(
                fontSize = if (dialedDigits.length > 12) 26.sp else 34.sp,
                fontFamily = settings.numberFont.toFontFamily(),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("dialed_number_display"),
              decorationBox = { innerTextField ->
                Box(
                  modifier = Modifier.fillMaxWidth(),
                  contentAlignment = Alignment.Center
                ) {
                  if (numberFieldValue.text.isEmpty()) {
                    Text(
                      text = "Enter number",
                      style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = settings.numberFont.toFontFamily(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        textAlign = TextAlign.Center
                      )
                    )
                  }
                  innerTextField()
                }
              }
            )
          }
        }

        if (dialedDigits.isNotEmpty()) {
          IconButton(
            onClick = { clipboardManager.setText(AnnotatedString(dialedDigits)) },
            modifier = Modifier
              .size(48.dp)
              .testTag("copy_number_button")
          ) {
            Icon(
              imageVector = Icons.Default.ContentCopy,
              contentDescription = "Copy phone number",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp)
            )
          }
        } else {
          Spacer(Modifier.size(48.dp))
        }
      }

      val formattedPreview = remember(dialedDigits) {
        if (dialedDigits.length >= 4 && !dialedDigits.contains('*') && !dialedDigits.contains('#')) {
          runCatching {
            AndroidPhoneNumberUtils.formatNumber(dialedDigits, Locale.getDefault().country)
          }.getOrNull()?.takeIf { it != dialedDigits }
        } else {
          null
        }
      }
      if (formattedPreview != null) {
        Text(
          text = formattedPreview,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = settings.numberFont.toFontFamily(),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    // Numeric Keypad
    val keyHeight = if (dpDesign.keyHeightDp != 66) dpDesign.keyHeightDp.coerceIn(48, 96).dp else settings.keypadButtonSize.heightDp.dp
    val gap = if (dpDesign.keySpacingDp != 12) dpDesign.keySpacingDp.coerceIn(4, 24).dp else settings.keypadSpacing.gapDp.dp
    val effectiveKeyShape = if (dpDesign.keyShape != DialpadShapeStyle.CIRCLE) dpDesign.keyShape else sonic.themeConfig.dialpadShapeStyle
    val dialpadShape = when (effectiveKeyShape) {
      DialpadShapeStyle.CIRCLE -> CircleShape
      DialpadShapeStyle.SQUIRCLE -> RoundedCornerShape(dpDesign.keyCornerRadiusDp.coerceIn(8, 28).dp)
      DialpadShapeStyle.PILL, DialpadShapeStyle.OVAL -> RoundedCornerShape(50)
      DialpadShapeStyle.CUSTOM -> RoundedCornerShape(dpDesign.keyCornerRadiusDp.coerceIn(4, 44).dp)
    }
    val dialpadButtonBg = dpDesign.keyBgColorArgb?.let { Color(it) }
      ?: Color(sonic.themeConfig.dialpadButtonColorArgb)
    val baseDialpadText = dpDesign.numberColorArgb?.let { Color(it) }
      ?: Color(sonic.themeConfig.dialpadTextColorArgb)
    val dialpadTextColor = if (dpDesign.autoContrastText) {
      ColorContrastMath.ensureContrastTextColor(baseDialpadText, dialpadButtonBg, sonic.themeConfig.isDark)
    } else baseDialpadText
    val letterBaseColor = dpDesign.letterColorArgb?.let { Color(it) }
      ?: MaterialTheme.colorScheme.onSurfaceVariant
    val dialpadLetterColor = if (dpDesign.autoContrastText) {
      ColorContrastMath.ensureContrastTextColor(letterBaseColor, dialpadButtonBg, sonic.themeConfig.isDark)
    } else letterBaseColor

    val dialNumberStyle = sonic.textStyleFor(
      id = TextElementId.DIALPAD_NUMBERS,
      base = MaterialTheme.typography.headlineMedium,
      fallbackFamily = settings.numberFont.toFontFamily(),
      fallbackColor = dialpadTextColor
    ).copy(
      color = dialpadTextColor,
      fontSize = sonic.themeConfig.resolveTextStyle(TextElementId.DIALPAD_NUMBERS).sizeSp.coerceIn(18f, 34f).sp
    )
    val dialLetterStyle = sonic.textStyleFor(
      id = TextElementId.DIALPAD_LETTERS,
      base = MaterialTheme.typography.labelSmall,
      fallbackFamily = settings.contactFont.toFontFamily(),
      fallbackColor = dialpadLetterColor
    ).copy(
      color = dialpadLetterColor,
      fontSize = sonic.themeConfig.resolveTextStyle(TextElementId.DIALPAD_LETTERS).sizeSp.coerceIn(8f, 15f).sp
    )

    val callBtnOverride = resolvedDialPad.buttons["dial_call_btn"]
    val callBtnColor = dpDesign.callBtnColorArgb?.let { Color(it) }
      ?: callBtnOverride?.bgColorArgb?.let { Color(it) }
      ?: sonic.callGreen
    val callBtnIconTint = dpDesign.callBtnIconTintArgb?.let { Color(it) } ?: Color.Black
    val callBtnShape = when (dpDesign.callBtnShape) {
      DialpadShapeStyle.CIRCLE -> CircleShape
      DialpadShapeStyle.SQUIRCLE -> RoundedCornerShape(dpDesign.callBtnCornerRadiusDp.coerceIn(8, 28).dp)
      DialpadShapeStyle.PILL, DialpadShapeStyle.OVAL -> RoundedCornerShape(50)
      DialpadShapeStyle.CUSTOM -> RoundedCornerShape(dpDesign.callBtnCornerRadiusDp.coerceIn(4, 44).dp)
    }
    val callBtnHeight = (callBtnOverride?.heightDp ?: keyHeight.value.toInt()).coerceIn(48, 96).dp
    val deleteBtnBg = dpDesign.deleteBtnColorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val deleteBtnTint = dpDesign.deleteBtnIconTintArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant
    val hasDialpadOnlyBg = dpWallpaper != null && dpDesign.wallpaperPlacement == DialPadWallpaperPlacement.DIALPAD_ONLY

    Box(
      modifier = Modifier
        .widthIn(max = 420.dp)
        .fillMaxWidth()
        .then(
          if (hasDialpadOnlyBg) {
            Modifier
              .clip(RoundedCornerShape(26.dp))
              .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(26.dp))
          } else Modifier
        )
    ) {
      if (hasDialpadOnlyBg) {
        ThemeBackgroundImageLayer(
          transform = dpWallpaper,
          lowRamMode = settings.lowRamMode,
          modifier = Modifier.matchParentSize()
        )
        if (dpDesign.amoledDarken > 0.01f) {
          Box(
            modifier = Modifier
              .matchParentSize()
              .background(Color.Black.copy(alpha = dpDesign.amoledDarken))
          )
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .then(if (hasDialpadOnlyBg) Modifier.padding(10.dp) else Modifier),
        verticalArrangement = Arrangement.spacedBy(gap)
      ) {
        DIAL_KEYS.forEach { row ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally)
          ) {
            row.forEach { key ->
              val speedDigit = key.digit.toIntOrNull()?.takeIf { it in 2..9 }
              val hasSpeed = speedDigit != null && speedDialMap.containsKey(speedDigit)
              val keyBorderMod = if (dpDesign.keyBorderWidthDp > 0.1f && dpDesign.keyBorderColorArgb != null) {
                Modifier.border(dpDesign.keyBorderWidthDp.dp, Color(dpDesign.keyBorderColorArgb), dialpadShape)
              } else Modifier
              LiquidGlassSurface(
                shape = dialpadShape,
                baseColor = dialpadButtonBg,
                accentTint = Color(resolvedDialPad.accentColorArgb),
                glassOpacityOverride = (dpDesign.keyAlpha * resolvedDialPad.glassOpacity).coerceIn(0.25f, 1.0f),
                modifier = Modifier
                  .weight(1f)
                  .height(keyHeight)
                  .then(keyBorderMod)
                  .combinedClickable(
                    onClick = {
                      if (settings.hapticDialPad) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                      }
                      insertAtCursor(key.digit)
                    },
                    onLongClick = {
                      if (settings.hapticDialPad) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                      }
                      when (key.digit) {
                        "0" -> insertAtCursor("+")
                        "1" -> SystemTelephonyHelper.callVoicemail(context)
                        else -> if (speedDigit != null) {
                          val dialed = onSpeedDial(speedDigit)
                          if (!dialed && settings.longPressCustomizationEnabled) {
                            onLongPressCustomize?.invoke(ThemeTargetScreen.DIAL_PAD, null)
                          }
                        }
                      }
                    }
                  )
                  .testTag("dial_key_${key.digit}")
              ) {
                Column(
                  modifier = Modifier.fillMaxSize(),
                  verticalArrangement = Arrangement.Center,
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Text(
                    text = key.digit,
                    style = dialNumberStyle,
                    maxLines = 1
                  )
                  if (key.digit == "1") {
                    Icon(
                      imageVector = Icons.Default.Voicemail,
                      contentDescription = "Voicemail",
                      tint = dialpadLetterColor,
                      modifier = Modifier.size(12.dp)
                    )
                  } else if (key.letters.isNotEmpty()) {
                    Text(
                      text = sonic.transformedText(
                        TextElementId.DIALPAD_LETTERS,
                        if (hasSpeed) "• ${key.letters}" else key.letters
                      ),
                      style = dialLetterStyle,
                      color = if (hasSpeed) sonic.callGreen else dialpadLetterColor,
                      maxLines = 1
                    )
                  }
                }
              }
            }
          }
        }

        // Bottom Call Action Row: Video Call | Emerald Call | Delete / Long-press Clear
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .height(keyHeight),
            contentAlignment = Alignment.Center
          ) {
            if (dialedDigits.isNotEmpty()) {
              IconButton(
                onClick = {
                  onPlaceCall(dialedDigits, null, true) {
                    simChooserForNumber = dialedDigits to true
                  }
                },
                modifier = Modifier
                  .size(54.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.surfaceVariant)
                  .testTag("video_call_button")
              ) {
                Icon(
                  imageVector = Icons.Default.Videocam,
                  contentDescription = "Video Call",
                  tint = MaterialTheme.colorScheme.onSurface
                )
              }
            }
          }

          LiquidGlassSurface(
            shape = callBtnShape,
            baseColor = callBtnColor,
            accentTint = Color.White,
            glassOpacityOverride = callBtnOverride?.alpha ?: 0.96f,
            onClick = {
              if (dialedDigits.isNotEmpty()) {
                onPlaceCall(dialedDigits, null, false) {
                  simChooserForNumber = dialedDigits to false
                }
              }
            },
            onLongPressCustomize = {
              onLongPressCustomize?.invoke(ThemeTargetScreen.DIAL_PAD, "dial_call_btn")
            },
            modifier = Modifier
              .weight(1f)
              .height(callBtnHeight)
              .testTag("call_button")
          ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.Call,
                contentDescription = "Place Call",
                tint = callBtnIconTint,
                modifier = Modifier.size(30.dp)
              )
            }
          }

          Box(
            modifier = Modifier
              .weight(1f)
              .height(keyHeight),
            contentAlignment = Alignment.Center
          ) {
            if (dialedDigits.isNotEmpty()) {
              Box(
                modifier = Modifier
                  .size(54.dp)
                  .clip(CircleShape)
                  .background(deleteBtnBg)
                  .combinedClickable(
                    onClick = deleteAtCursor,
                    onLongClick = clearAllDigits
                  )
                  .testTag("backspace_button"),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Backspace,
                  contentDescription = "Delete digit (long press to clear)",
                  tint = deleteBtnTint
                )
              }
            }
          }
        }
      }
    }
    }
  }

  simChooserForNumber?.let { (number, isVideo) ->
    SimSelectionDialog(
      number = number,
      sims = sims,
      onSelectSim = { slot ->
        simChooserForNumber = null
        onPlaceCall(number, slot, isVideo) {}
      },
      onDismiss = { simChooserForNumber = null }
    )
  }

  if (showAddContactDialog) {
    AddEditContactDialog(
      initialNumbers = listOf(dialedDigits),
      title = "Add to Contacts",
      onSave = { name, numbers ->
        onSaveContact(name, numbers)
        showAddContactDialog = false
      },
      onDismiss = { showAddContactDialog = false }
    )
  }
}

@Composable
private fun FavouriteQuickTile(
  contact: ContactItem,
  showPhoto: Boolean = true,
  onCall: () -> Unit,
  onMessage: () -> Unit
) {
  val sonic = LocalSonicColors.current
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .width(126.dp)
      .border(1.dp, sonic.dividerSubtle, RoundedCornerShape(18.dp))
      .clickable(onClick = onCall)
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Box(contentAlignment = Alignment.BottomEnd) {
        ContactAvatar(
          name = contact.displayName,
          photoUri = contact.photoUri,
          size = 44.dp,
          customPhoto = contact.customPhoto,
          showPhoto = showPhoto
        )
        Icon(
          imageVector = Icons.Default.Star,
          contentDescription = null,
          tint = sonic.callGreen,
          modifier = Modifier.size(14.dp)
        )
      }
      Text(
        text = contact.displayName,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = onCall, modifier = Modifier.size(32.dp)) {
          Icon(Icons.Default.Call, contentDescription = "Call", tint = sonic.callGreen, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onMessage, modifier = Modifier.size(32.dp)) {
          Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "SMS", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialerRecentCallRow(
  item: CallLogItem,
  settings: SonicSettings,
  onTapRow: () -> Unit,
  onLongPressRow: () -> Unit,
  onDirectCall: () -> Unit
) {
  val sonic = LocalSonicColors.current
  val isMissedOrRejected = item.callType == CallLog.Calls.MISSED_TYPE ||
    item.callType == CallLog.Calls.REJECTED_TYPE
  val title = item.cachedName?.takeIf { it.isNotBlank() } ?: item.number
  val callIcon = when (item.callType) {
    CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade
    CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE -> Icons.AutoMirrored.Filled.CallMissed
    else -> Icons.AutoMirrored.Filled.CallReceived
  }
  val timeText = remember(item.dateMillis) {
    DateUtils.getRelativeTimeSpanString(
      item.dateMillis,
      System.currentTimeMillis(),
      DateUtils.MINUTE_IN_MILLIS,
      DateUtils.FORMAT_ABBREV_RELATIVE
    ).toString()
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .combinedClickable(
        onClick = onTapRow,
        onLongClick = onLongPressRow
      )
      .padding(horizontal = 8.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    ContactAvatar(
      name = title,
      photoUri = item.photoUri,
      size = 38.dp,
      customPhoto = item.customPhoto,
      showPhoto = settings.showContactPhotosInDialpad
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontFamily = if (!item.cachedName.isNullOrBlank()) {
          settings.contactFont.toFontFamily()
        } else {
          settings.numberFont.toFontFamily()
        },
        color = if (isMissedOrRejected) sonic.declineRed else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Icon(
          imageVector = callIcon,
          contentDescription = null,
          tint = if (isMissedOrRejected) sonic.declineRed else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(13.dp)
        )
        Text(
          text = buildString {
            append(timeText)
            item.simDisplayLabel?.let { append(" • $it") }
            if (!item.cachedName.isNullOrBlank() && item.number.isNotBlank()) {
              append(" • ${item.number}")
            }
          },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
    IconButton(
      onClick = onDirectCall,
      modifier = Modifier.size(48.dp)
    ) {
      Icon(
        imageVector = Icons.Default.Call,
        contentDescription = "Call $title",
        tint = sonic.callGreen,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}
