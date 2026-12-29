package com.nexfm.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.FeatureSettings

/** Token dimensi terpusat untuk Navigation Drawer & Sidebar. */
data class DrawerTokens(
    val compact: Boolean,
    val width: Dp,
    val outerPadH: Dp,
    val outerPadV: Dp,
    val innerPad: Dp,
    val corner: Dp,
    val sectionSpacing: Dp,
    val listSpacing: Dp,
    val headerTitleSp: TextUnit,
    val headerSubSp: TextUnit,
    val sectionLabelSp: TextUnit,
    val cardCorner: Dp,
    val cardPad: Dp,
    val cardSpacing: Dp,
    val itemCorner: Dp,
    val itemPadH: Dp,
    val itemPadV: Dp,
    val itemSpacing: Dp,
    val iconSize: Dp,
    val volumeIconSize: Dp,
    val itemTitleSp: TextUnit,
    val itemSubSp: TextUnit,
    val barHeight: Dp,
    val showItemSubtitle: Boolean,
)

/** Token dimensi terpusat untuk Menu, Dropdown, dan Popup aksi. */
data class MenuTokens(
    val compact: Boolean,
    val rowCorner: Dp,
    val rowPadH: Dp,
    val rowPadV: Dp,
    val rowSpacing: Dp,
    val listSpacing: Dp,
    val iconSize: Dp,
    val textSp: TextUnit,
    val dropdownPadH: Dp,
    val dropdownPadV: Dp,
    val dropdownTextSp: TextUnit,
    val dropdownIconSize: Dp,
)

/** Token dimensi terpusat untuk Dialog & Bottom Sheet. */
data class DialogTokens(
    val compact: Boolean,
    val outerMargin: Dp,
    val pad: Dp,
    val spacing: Dp,
    val corner: Dp,
    val titleSp: TextUnit,
    val subtitleSp: TextUnit,
    val bodySp: TextUnit,
    val listSpacing: Dp,
    val cardCorner: Dp,
    val cardPadH: Dp,
    val cardPadV: Dp,
    val iconSize: Dp,
    val sheetMarginH: Dp,
    val sheetMarginV: Dp,
    val sheetPadH: Dp,
    val sheetPadTop: Dp,
    val sheetPadBottom: Dp,
    val sheetHandleW: Dp,
    val sheetHandleH: Dp,
    val sheetTabPadH: Dp,
    val sheetTabHeight: Dp,
    val sheetTabSp: TextUnit,
    val sheetTabIcon: Dp,
    val sheetHeaderHeight: Dp,
)

/** Token dimensi terpusat untuk Top Bar & Header Tab Panel. */
data class TopBarTokens(
    val compact: Boolean,
    val barPadH: Dp,
    val barPadV: Dp,
    val corner: Dp,
    val iconSize: Dp,
    val titleSp: TextUnit,
    val subSp: TextUnit,
    val paneHeaderPadH: Dp,
    val paneHeaderPadV: Dp,
    val paneTitleSp: TextUnit,
    val paneMetaSp: TextUnit,
    val paneBadgeSp: TextUnit,
    val paneActionIconSize: Dp,
)

/** Token dimensi terpusat untuk Bottom Toolbar, Batch Tools & Mini Audio Player. */
data class BottomBarTokens(
    val compact: Boolean,
    val barPadH: Dp,
    val barPadV: Dp,
    val corner: Dp,
    val hideHandle: Boolean,
    val iconSize: Dp,
    val accentIconSize: Dp,
    val barHeight: Dp,
    val miniAudioPadH: Dp,
    val miniAudioPadV: Dp,
    val miniAudioThumb: Dp,
    val miniAudioIcon: Dp,
    val miniAudioTitleSp: TextUnit,
)

/** Token dimensi terpusat untuk Daftar Pengaturan & Panel Sistem. */
data class SettingsTokens(
    val compact: Boolean,
    val screenPadH: Dp,
    val screenPadV: Dp,
    val groupSpacing: Dp,
    val cardPad: Dp,
    val cardCorner: Dp,
    val rowSpacing: Dp,
    val sectionHeadSp: TextUnit,
    val sectionHeadTopPad: Dp,
    val titleSp: TextUnit,
    val subSp: TextUnit,
    val chipHeight: Dp,
    val chipPadH: Dp,
    val chipSp: TextUnit,
    val switchScale: Float,
    val indentStart: Dp,
)

/** Kumpulan seluruh token Compact Mode non-direktori yang diperbarui secara real-time. */
data class CompactUiTokens(
    val drawer: DrawerTokens,
    val menu: MenuTokens,
    val dialog: DialogTokens,
    val topBar: TopBarTokens,
    val bottomBar: BottomBarTokens,
    val settings: SettingsTokens,
) {
    companion object {
        fun from(fs: FeatureSettings): CompactUiTokens = CompactUiTokens(
            drawer = if (fs.compactDrawer) {
                DrawerTokens(
                    compact = true,
                    width = 264.dp,
                    outerPadH = 4.dp,
                    outerPadV = 4.dp,
                    innerPad = 8.dp,
                    corner = 16.dp,
                    sectionSpacing = 5.dp,
                    listSpacing = 3.dp,
                    headerTitleSp = 13.5.sp,
                    headerSubSp = 9.5.sp,
                    sectionLabelSp = 9.5.sp,
                    cardCorner = 10.dp,
                    cardPad = 7.dp,
                    cardSpacing = 3.dp,
                    itemCorner = 8.dp,
                    itemPadH = 8.dp,
                    itemPadV = 5.dp,
                    itemSpacing = 7.dp,
                    iconSize = 15.dp,
                    volumeIconSize = 16.dp,
                    itemTitleSp = 11.sp,
                    itemSubSp = 9.sp,
                    barHeight = 4.dp,
                    showItemSubtitle = false,
                )
            } else {
                DrawerTokens(
                    compact = false,
                    width = 304.dp,
                    outerPadH = 8.dp,
                    outerPadV = 8.dp,
                    innerPad = 14.dp,
                    corner = 24.dp,
                    sectionSpacing = 10.dp,
                    listSpacing = 8.dp,
                    headerTitleSp = 16.sp,
                    headerSubSp = 11.sp,
                    sectionLabelSp = 11.sp,
                    cardCorner = 14.dp,
                    cardPad = 12.dp,
                    cardSpacing = 6.dp,
                    itemCorner = 12.dp,
                    itemPadH = 12.dp,
                    itemPadV = 10.dp,
                    itemSpacing = 10.dp,
                    iconSize = 18.dp,
                    volumeIconSize = 20.dp,
                    itemTitleSp = 12.sp,
                    itemSubSp = 10.sp,
                    barHeight = 6.dp,
                    showItemSubtitle = true,
                )
            },
            menu = if (fs.compactMenusPopups) {
                MenuTokens(
                    compact = true,
                    rowCorner = 9.dp,
                    rowPadH = 9.dp,
                    rowPadV = 6.dp,
                    rowSpacing = 7.dp,
                    listSpacing = 3.dp,
                    iconSize = 16.dp,
                    textSp = 11.5.sp,
                    dropdownPadH = 10.dp,
                    dropdownPadV = 4.dp,
                    dropdownTextSp = 11.5.sp,
                    dropdownIconSize = 16.dp,
                )
            } else {
                MenuTokens(
                    compact = false,
                    rowCorner = 14.dp,
                    rowPadH = 12.dp,
                    rowPadV = 11.dp,
                    rowSpacing = 10.dp,
                    listSpacing = 6.dp,
                    iconSize = 20.dp,
                    textSp = 13.sp,
                    dropdownPadH = 14.dp,
                    dropdownPadV = 8.dp,
                    dropdownTextSp = 13.sp,
                    dropdownIconSize = 18.dp,
                )
            },
            dialog = if (fs.compactDialogsSheets) {
                DialogTokens(
                    compact = true,
                    outerMargin = 12.dp,
                    pad = 11.dp,
                    spacing = 5.dp,
                    corner = 16.dp,
                    titleSp = 13.5.sp,
                    subtitleSp = 9.5.sp,
                    bodySp = 11.sp,
                    listSpacing = 3.5.dp,
                    cardCorner = 9.dp,
                    cardPadH = 8.dp,
                    cardPadV = 5.dp,
                    iconSize = 16.dp,
                    sheetMarginH = 4.dp,
                    sheetMarginV = 3.dp,
                    sheetPadH = 8.dp,
                    sheetPadTop = 4.dp,
                    sheetPadBottom = 6.dp,
                    sheetHandleW = 34.dp,
                    sheetHandleH = 3.dp,
                    sheetTabPadH = 8.dp,
                    sheetTabHeight = 28.dp,
                    sheetTabSp = 10.5.sp,
                    sheetTabIcon = 13.dp,
                    sheetHeaderHeight = 48.dp,
                )
            } else {
                DialogTokens(
                    compact = false,
                    outerMargin = 24.dp,
                    pad = 18.dp,
                    spacing = 10.dp,
                    corner = 24.dp,
                    titleSp = 16.sp,
                    subtitleSp = 11.sp,
                    bodySp = 12.5.sp,
                    listSpacing = 6.dp,
                    cardCorner = 12.dp,
                    cardPadH = 12.dp,
                    cardPadV = 10.dp,
                    iconSize = 20.dp,
                    sheetMarginH = 8.dp,
                    sheetMarginV = 6.dp,
                    sheetPadH = 12.dp,
                    sheetPadTop = 6.dp,
                    sheetPadBottom = 10.dp,
                    sheetHandleW = 42.dp,
                    sheetHandleH = 4.dp,
                    sheetTabPadH = 12.dp,
                    sheetTabHeight = 34.dp,
                    sheetTabSp = 11.5.sp,
                    sheetTabIcon = 15.dp,
                    sheetHeaderHeight = 48.dp,
                )
            },
            topBar = if (fs.compactTopBarTabs) {
                TopBarTokens(
                    compact = true,
                    barPadH = 2.dp,
                    barPadV = 0.dp,
                    corner = 12.dp,
                    iconSize = 16.dp,
                    titleSp = 10.5.sp,
                    subSp = 9.sp,
                    paneHeaderPadH = 6.dp,
                    paneHeaderPadV = 2.dp,
                    paneTitleSp = 9.5.sp,
                    paneMetaSp = 7.8.sp,
                    paneBadgeSp = 7.sp,
                    paneActionIconSize = 14.dp,
                )
            } else {
                TopBarTokens(
                    compact = false,
                    barPadH = 8.dp,
                    barPadV = 2.dp,
                    corner = 24.dp,
                    iconSize = 20.dp,
                    titleSp = 13.sp,
                    subSp = 10.sp,
                    paneHeaderPadH = 8.dp,
                    paneHeaderPadV = 4.dp,
                    paneTitleSp = 11.sp,
                    paneMetaSp = 9.sp,
                    paneBadgeSp = 8.sp,
                    paneActionIconSize = 16.dp,
                )
            },
            bottomBar = if (fs.compactBottomBatchTools) {
                BottomBarTokens(
                    compact = true,
                    barPadH = 2.dp,
                    barPadV = 0.dp,
                    corner = 12.dp,
                    hideHandle = true,
                    iconSize = 16.dp,
                    accentIconSize = 17.dp,
                    barHeight = 48.dp,
                    miniAudioPadH = 4.dp,
                    miniAudioPadV = 0.dp,
                    miniAudioThumb = 26.dp,
                    miniAudioIcon = 16.dp,
                    miniAudioTitleSp = 10.5.sp,
                )
            } else {
                BottomBarTokens(
                    compact = false,
                    barPadH = 6.dp,
                    barPadV = 4.dp,
                    corner = 24.dp,
                    hideHandle = false,
                    iconSize = 20.dp,
                    accentIconSize = 22.dp,
                    barHeight = 48.dp,
                    miniAudioPadH = 8.dp,
                    miniAudioPadV = 4.dp,
                    miniAudioThumb = 32.dp,
                    miniAudioIcon = 20.dp,
                    miniAudioTitleSp = 12.sp,
                )
            },
            settings = if (fs.compactSettingsList) {
                SettingsTokens(
                    compact = true,
                    screenPadH = 8.dp,
                    screenPadV = 6.dp,
                    groupSpacing = 6.dp,
                    cardPad = 9.dp,
                    cardCorner = 14.dp,
                    rowSpacing = 4.dp,
                    sectionHeadSp = 11.sp,
                    sectionHeadTopPad = 2.dp,
                    titleSp = 11.sp,
                    subSp = 9.2.sp,
                    chipHeight = 32.dp,
                    chipPadH = 10.dp,
                    chipSp = 11.sp,
                    switchScale = 0.80f,
                    indentStart = 12.dp,
                )
            } else {
                SettingsTokens(
                    compact = false,
                    screenPadH = 14.dp,
                    screenPadV = 12.dp,
                    groupSpacing = 12.dp,
                    cardPad = 14.dp,
                    cardCorner = 20.dp,
                    rowSpacing = 10.dp,
                    sectionHeadSp = 14.sp,
                    sectionHeadTopPad = 4.dp,
                    titleSp = 12.5.sp,
                    subSp = 10.5.sp,
                    chipHeight = 40.dp,
                    chipPadH = 14.dp,
                    chipSp = 12.sp,
                    switchScale = 1f,
                    indentStart = 16.dp,
                )
            },
        )
    }
}

val LocalCompactUi = compositionLocalOf { CompactUiTokens.from(FeatureSettings()) }

object NxCompact {
    val tokens: CompactUiTokens
        @Composable @ReadOnlyComposable get() = LocalCompactUi.current
}
