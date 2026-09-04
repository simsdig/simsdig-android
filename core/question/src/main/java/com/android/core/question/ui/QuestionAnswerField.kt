package com.android.core.question.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.adaptive.WindowWidth
import com.android.core.designsystem.adaptive.rememberWindowWidth
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Secondary500
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.question.model.AnswerResponse
import com.android.core.question.model.Question
import com.android.core.question.model.QuestionOption
import com.android.core.question.model.QuestionType

/**
 * Dispatches to the type-specific renderer for [question], round-tripping through [AnswerResponse].
 *
 * Every renderer takes the width the caller gives it and, above [WindowWidth.COMPACT], bounds the
 * controls that are short by contract (see [AnswerFieldWidth]). MULTIPLE_CHOICE, MULTIPLE_ANSWER and
 * ESSAY deliberately keep the whole column: an option carries whatever the author wrote — a
 * paragraph, a formula, an `<img>` (CR-579) — and an option row has to stay a row, so narrowing it
 * would only make a long option or a figure smaller than it needs to be. Bounding the *column* is
 * the caller's job, and on the exam runner the question card is capped at
 * `Dimens.MAX_CONTENT_WIDTH`.
 */
@Composable
fun QuestionAnswerField(
    question: Question,
    response: AnswerResponse,
    enabled: Boolean,
    onResponseChange: (AnswerResponse) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (question.type) {
        QuestionType.MULTIPLE_CHOICE -> SingleChoiceField(
            options = question.options,
            selectedId = (response as? AnswerResponse.SingleChoice)?.selectedOptionId,
            enabled = enabled,
            onSelect = { onResponseChange(AnswerResponse.SingleChoice(it)) },
            modifier = modifier,
        )

        QuestionType.MULTIPLE_ANSWER -> MultipleAnswerField(
            options = question.options,
            selectedIds = (response as? AnswerResponse.MultipleChoice)?.selectedOptionIds.orEmpty(),
            enabled = enabled,
            onToggle = { optionId, checked ->
                val current = (response as? AnswerResponse.MultipleChoice)?.selectedOptionIds.orEmpty()
                val next = if (checked) current + optionId else current - optionId
                onResponseChange(AnswerResponse.MultipleChoice(next))
            },
            modifier = modifier,
        )

        QuestionType.TRUE_FALSE -> TrueFalseField(
            value = (response as? AnswerResponse.TrueFalseAnswer)?.value,
            enabled = enabled,
            onSelect = { onResponseChange(AnswerResponse.TrueFalseAnswer(it)) },
            modifier = modifier,
        )

        QuestionType.SHORT_ANSWER -> ShortTextField(
            value = (response as? AnswerResponse.ShortAnswer)?.text.orEmpty(),
            enabled = enabled,
            singleLine = true,
            onChange = { onResponseChange(AnswerResponse.ShortAnswer(it)) },
            modifier = modifier,
        )

        QuestionType.ESSAY -> ShortTextField(
            value = (response as? AnswerResponse.Essay)?.text.orEmpty(),
            enabled = enabled,
            singleLine = false,
            onChange = { onResponseChange(AnswerResponse.Essay(it)) },
            modifier = modifier,
        )

        QuestionType.NUMERIC -> NumericField(
            value = (response as? AnswerResponse.Numeric)?.value,
            unit = question.numericUnit,
            enabled = enabled,
            onChange = { onResponseChange(AnswerResponse.Numeric(it)) },
            modifier = modifier,
        )

        QuestionType.MATCHING -> MatchingField(
            left = question.matchingLeft,
            right = question.matchingRight,
            pairs = (response as? AnswerResponse.Matching)?.pairs.orEmpty(),
            enabled = enabled,
            onPairChange = { leftId, rightId ->
                val current = (response as? AnswerResponse.Matching)?.pairs.orEmpty()
                onResponseChange(AnswerResponse.Matching(current + (leftId to rightId)))
            },
            modifier = modifier,
        )

        QuestionType.ORDERING -> OrderingField(
            items = question.orderingItems,
            order = (response as? AnswerResponse.Ordering)?.order.orEmpty(),
            enabled = enabled,
            onReorder = { onResponseChange(AnswerResponse.Ordering(it)) },
            modifier = modifier,
        )

        QuestionType.FILL_BLANK -> FillBlankField(
            blankIds = question.blankIds,
            blanks = (response as? AnswerResponse.FillBlank)?.blanks.orEmpty(),
            enabled = enabled,
            onBlankChange = { blankId, text ->
                val current = (response as? AnswerResponse.FillBlank)?.blanks.orEmpty()
                onResponseChange(AnswerResponse.FillBlank(current + (blankId to text)))
            },
            modifier = modifier,
        )
    }
}

/**
 * How wide a control that is *short by nature* is allowed to get, whatever column it was handed.
 *
 * Some answer types carry as much as the author wrote — an option's rich content, an essay — and
 * those keep the full width of the question card. The rest are short by contract: a number, a word
 * in a blank, a "Benar / Salah" pair, the item to put in order. Stretched across a tablet those turn
 * into ribbons, and on an ordering row the reorder buttons end up half a screen away from the text
 * they move, which is a reach problem rather than only an ugly one.
 *
 * Applied through [Modifier.answerWidth], which does nothing at [WindowWidth.COMPACT] — so this is a
 * tablet-only bound and phone rendering is untouched at *every* phone width, including the 599dp
 * upper edge of the compact bucket, rather than only at the 412dp a phone preview happens to use.
 */
private object AnswerFieldWidth {
    /** The "Benar" / "Salah" pair. */
    val TRUE_FALSE = 360.dp

    /** A number, plus its unit suffix. */
    val NUMERIC = 260.dp

    /** A word or a short phrase: SHORT_ANSWER, and each blank of a FILL_BLANK. */
    val SHORT_TEXT = 420.dp

    /** An ORDERING row, so its up/down buttons stay next to the item they reorder. */
    val ORDERING_ROW = 560.dp
}

/**
 * [max], but only above [WindowWidth.COMPACT]. Takes the bucket as a parameter rather than reading
 * it so the caller resolves [rememberWindowWidth] once at the top of its own composable, never
 * inside a `forEach` over options or blanks.
 */
private fun Modifier.answerWidth(width: WindowWidth, max: Dp): Modifier =
    if (width == WindowWidth.COMPACT) this else widthIn(max = max)

/** A/B/C/D… badge for option N — the answer-sheet vocabulary students already know from paper exams. */
private fun optionLetter(index: Int): String = ('A' + index).toString()

@Composable
private fun OptionLetterBadge(letter: String, selected: Boolean, enabled: Boolean) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (selected) Primary else Color.Transparent)
            .border(width = 1.dp, color = if (selected) Primary else InputBorderLight, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = when {
                selected -> Color.White
                enabled -> TextSecondaryLight
                else -> TextSecondaryLight.copy(alpha = 0.5f)
            },
        )
    }
}

@Composable
private fun SingleChoiceField(
    options: List<QuestionOption>,
    selectedId: String?,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEachIndexed { index, option ->
            val selected = option.id == selectedId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .background(if (selected) Primary.copy(alpha = 0.08f) else Color.Transparent)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) Primary else DividerLight,
                        shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
                    )
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(option.id) },
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OptionLetterBadge(letter = optionLetter(index), selected = selected, enabled = enabled)
                Spacer(Modifier.width(12.dp))
                QuestionRichText(
                    html = option.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MultipleAnswerField(
    options: List<QuestionOption>,
    selectedIds: Set<String>,
    enabled: Boolean,
    onToggle: (optionId: String, checked: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEachIndexed { index, option ->
            val checked = option.id in selectedIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .background(if (checked) Primary.copy(alpha = 0.08f) else Color.Transparent)
                    .border(
                        width = if (checked) 1.5.dp else 1.dp,
                        color = if (checked) Primary else DividerLight,
                        shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
                    )
                    .toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Checkbox,
                        onValueChange = { onToggle(option.id, it) },
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OptionLetterBadge(letter = optionLetter(index), selected = checked, enabled = enabled)
                Spacer(Modifier.width(12.dp))
                QuestionRichText(
                    html = option.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                if (checked) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrueFalseField(
    value: Boolean?,
    enabled: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowWidth = rememberWindowWidth()
    Row(
        modifier = modifier
            .answerWidth(windowWidth, AnswerFieldWidth.TRUE_FALSE)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        listOf(true to "Benar", false to "Salah").forEach { (option, label) ->
            val selected = value == option
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .background(if (selected) Primary else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (selected) Primary else DividerLight,
                        shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
                    )
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(option) },
                    )
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) Color.White else TextPrimaryLight,
                )
            }
        }
    }
}

/**
 * SHORT_ANSWER when [singleLine], ESSAY otherwise. The two differ in more than line count on a
 * tablet: a short answer is a word or a phrase and is bounded, an essay is prose the student writes
 * at length and keeps the full column.
 */
@Composable
private fun ShortTextField(
    value: String,
    enabled: Boolean,
    singleLine: Boolean,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowWidth = rememberWindowWidth()
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 5,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (singleLine) Modifier.answerWidth(windowWidth, AnswerFieldWidth.SHORT_TEXT) else Modifier,
            ),
        placeholder = { Text(if (singleLine) "Jawaban kamu" else "Tulis jawaban kamu di sini") },
        shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Primary,
            unfocusedBorderColor = InputBorderLight,
            cursorColor = Primary,
        ),
    )
}

@Composable
private fun NumericField(
    value: Double?,
    unit: String?,
    enabled: Boolean,
    onChange: (Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowWidth = rememberWindowWidth()
    var text by remember(value) { mutableStateOf(value?.let { formatNumeric(it) } ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw
            onChange(raw.trim().replace(',', '.').toDoubleOrNull())
        },
        enabled = enabled,
        singleLine = true,
        modifier = modifier
            .fillMaxWidth()
            .answerWidth(windowWidth, AnswerFieldWidth.NUMERIC),
        placeholder = { Text("Jawaban angka") },
        suffix = unit?.let { { Text(it, color = TextSecondaryLight) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Primary,
            unfocusedBorderColor = InputBorderLight,
            cursorColor = Primary,
        ),
    )
}

private fun formatNumeric(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

/**
 * MATCHING: one card per left-hand item, each with the dropdown that pairs it.
 *
 * The item and its dropdown stack on a phone, where there is no room for anything else, and sit
 * side by side above [WindowWidth.COMPACT] — the only answer type whose own shape is two columns, so
 * the extra width buys the pairing being readable across rather than in a zig-zag down the card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchingField(
    left: List<QuestionOption>,
    right: List<QuestionOption>,
    pairs: Map<String, String>,
    enabled: Boolean,
    onPairChange: (leftId: String, rightId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sideBySide = rememberWindowWidth() != WindowWidth.COMPACT

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        left.forEachIndexed { index, leftOption ->
            var expanded by remember { mutableStateOf(false) }
            val selectedRightId = pairs[leftOption.id]
            val selectedRightText = right.find { it.id == selectedRightId }?.text
            val isPaired = selectedRightId != null

            // The item and the dropdown are the same two children either way; only the container
            // that arranges them changes, so the phone path stays the Column it has always been.
            val itemLabel: @Composable (Modifier) -> Unit = { rowModifier ->
                Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
                    OptionLetterBadge(letter = optionLetter(index), selected = isPaired, enabled = enabled)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = leftOption.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimaryLight,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            val pairPicker: @Composable (Modifier) -> Unit = { boxModifier ->
                ExposedDropdownMenuBox(
                    expanded = expanded && enabled,
                    onExpandedChange = { if (enabled) expanded = it },
                    modifier = boxModifier,
                ) {
                    OutlinedTextField(
                        value = selectedRightText ?: "Pilih pasangan",
                        onValueChange = {},
                        readOnly = true,
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Primary,
                            unfocusedBorderColor = InputBorderLight,
                        ),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        right.forEach { rightOption ->
                            DropdownMenuItem(
                                text = { Text(rightOption.text) },
                                onClick = {
                                    expanded = false
                                    onPairChange(leftOption.id, rightOption.id)
                                },
                            )
                        }
                    }
                }
            }

            val cardModifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                .border(
                    width = if (isPaired) 1.5.dp else 1.dp,
                    color = if (isPaired) Primary else DividerLight,
                    shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
                )
                .padding(14.dp)

            if (sideBySide) {
                Row(
                    modifier = cardModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // An even split rather than a fixed picker width: the left item is whatever the
                    // author wrote and the right options are usually shorter, and at the 600dp low
                    // edge of MEDIUM a fixed picker would leave the item too little to read.
                    itemLabel(Modifier.weight(1f))
                    pairPicker(Modifier.weight(1f))
                }
            } else {
                // Both children keep the modifiers they had before the two-arrangement split, so the
                // phone path is the same Column it always was.
                Column(modifier = cardModifier) {
                    itemLabel(Modifier)
                    Spacer(Modifier.height(10.dp))
                    pairPicker(Modifier)
                }
            }
        }
    }
}

@Composable
private fun OrderingField(
    items: List<QuestionOption>,
    order: List<String>,
    enabled: Boolean,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowWidth = rememberWindowWidth()
    val itemsById = items.associateBy { it.id }
    val orderedIds = order.ifEmpty { items.map { it.id } }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        orderedIds.forEachIndexed { index, itemId ->
            val option = itemsById[itemId] ?: return@forEachIndexed
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // Bounded rather than full-bleed on a tablet: the up/down buttons live at the
                    // end of the row, and across a landscape tablet they would sit a hand's travel
                    // away from the item whose position they change.
                    .answerWidth(windowWidth, AnswerFieldWidth.ORDERING_ROW)
                    .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .border(width = 1.dp, color = DividerLight, shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(26.dp).clip(CircleShape).background(Secondary500.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Secondary500,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = option.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimaryLight,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    enabled = enabled && index > 0,
                    onClick = { onReorder(orderedIds.swapped(index, index - 1)) },
                ) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Naikkan urutan", tint = Primary)
                }
                IconButton(
                    enabled = enabled && index < orderedIds.lastIndex,
                    onClick = { onReorder(orderedIds.swapped(index, index + 1)) },
                ) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Turunkan urutan", tint = Primary)
                }
            }
        }
    }
}

private fun List<String>.swapped(a: Int, b: Int): List<String> =
    toMutableList().also { it[a] = this[b]; it[b] = this[a] }

@Composable
private fun FillBlankField(
    blankIds: List<String>,
    blanks: Map<String, String>,
    enabled: Boolean,
    onBlankChange: (blankId: String, text: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowWidth = rememberWindowWidth()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blankIds.forEachIndexed { index, blankId ->
            OutlinedTextField(
                value = blanks[blankId].orEmpty(),
                onValueChange = { onBlankChange(blankId, it) },
                enabled = enabled,
                singleLine = true,
                label = { Text("Isian ${index + 1}") },
                modifier = Modifier
                    .fillMaxWidth()
                    .answerWidth(windowWidth, AnswerFieldWidth.SHORT_TEXT),
                shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Primary,
                    unfocusedBorderColor = InputBorderLight,
                    cursorColor = Primary,
                ),
            )
        }
    }
}
