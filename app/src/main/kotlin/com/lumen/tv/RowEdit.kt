package com.lumen.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import kotlinx.coroutines.delay

/**
 * Eigene Reihe anlegen (rowId = null) oder bearbeiten: Name eingeben, Apps antippen/auswählen,
 * mit ▲ ▼ die Reihenfolge festlegen. „Speichern“ legt die Reihe an bzw. übernimmt die Änderungen.
 */
@Composable
fun RowEditDialog(vm: HomeViewModel, rowId: String?, apps: List<TvApp>, onClose: () -> Unit) {
    val existing = remember(rowId) { rowId?.let { id -> vm.prefs.value.rows.firstOrNull { it.id == id } } }
    var name by remember { mutableStateOf(existing?.shownTitle().orEmpty()) }
    var picked by remember { mutableStateOf(existing?.pkgs.orEmpty()) }
    var query by remember { mutableStateOf("") }
    var editName by remember { mutableStateOf(false) }
    var editQuery by remember { mutableStateOf(false) }
    val nameField = remember { FocusRequester() }
    val queryField = remember { FocusRequester() }
    val first = remember { FocusRequester() }
    LaunchedEffect(editName) { if (editName) { delay(80); runCatching { nameField.requestFocus() } } }
    LaunchedEffect(editQuery) { if (editQuery) { delay(80); runCatching { queryField.requestFocus() } } }
    LaunchedEffect(Unit) { delay(150); runCatching { first.requestFocus() } }

    fun labelOf(pkg: String) = apps.firstOrNull { it.pkg == pkg }?.label ?: pkg
    fun move(i: Int, d: Int) {
        val j = i + d
        if (j in picked.indices) picked = picked.toMutableList().apply { add(j, removeAt(i)) }
    }
    val list = apps.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
        .sortedBy { it.label.lowercase() }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.also { spatialBlur(it) }?.setDimAmount(0f)
        NeoSheet(
            Ico.GRID,
            if (existing == null) t("Neue Reihe anlegen", "Create new row") else t("Reihe bearbeiten", "Edit row"),
            t("Name eingeben, Apps antippen, mit ▲ ▼ sortieren und speichern.", "Enter a name, tap apps, sort with ▲ ▼ and save."),
            width = dlgW(900),
        ) {
            SettingLine(t("Name", "Name"), name.ifEmpty { "—" }, Modifier.focusRequester(first)) { editName = true }
            if (editName) BasicTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 19.sp), cursorBrush = SolidColor(NeoCyan),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { editName = false }),
                modifier = Modifier.fillMaxWidth().background(NeoGlass, RoundedCornerShape(14.dp)).border(2.dp, NeoYellow, RoundedCornerShape(14.dp)).padding(14.dp).focusRequester(nameField),
            )
            SettingLine(t("Suche", "Search"), query.ifEmpty { "—" }) { editQuery = true }
            if (editQuery) BasicTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 19.sp), cursorBrush = SolidColor(NeoCyan),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { editQuery = false }),
                modifier = Modifier.fillMaxWidth().background(NeoGlass, RoundedCornerShape(14.dp)).border(2.dp, NeoYellow, RoundedCornerShape(14.dp)).padding(14.dp).focusRequester(queryField),
            )
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (picked.isNotEmpty()) {
                    item { Hint(t("In der Reihe (Reihenfolge):", "In the row (order):")) }
                    itemsIndexed(picked, key = { _, p -> "p_$p" }) { i, pkg ->
                        Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SettingLine("${i + 1}. ${labelOf(pkg)}", t("entfernen", "remove"), Modifier.weight(1f)) { picked = picked - pkg }
                            Pill("▲") { move(i, -1) }
                            Pill("▼") { move(i, 1) }
                        }
                    }
                }
                item { Hint(t("Alle Apps – antippen zum Hinzufügen:", "All apps – tap to add:")) }
                items(list.filter { it.pkg !in picked }, key = { "a_" + it.pkg }) { a ->
                    SettingLine(a.label, t("+ hinzufügen", "+ add")) { picked = picked + a.pkg }
                }
                item {
                    Row(Modifier.padding(start = 12.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pill(t("Speichern", "Save")) {
                            val title = name.trim().ifEmpty { t("Meine Reihe", "My row") }
                            vm.saveRow(rowId, title, picked)
                            onClose()
                        }
                        Pill(t("Abbrechen", "Cancel")) { onClose() }
                    }
                }
            }
        }
    }
}
