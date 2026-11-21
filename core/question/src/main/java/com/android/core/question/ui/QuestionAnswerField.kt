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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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
import com.android.core.question.model.isPickLimitReached
import com.android.core.question.model.toggledPicks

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

        QuestionType.MULTIPLE_ANSWER -> {
            val selectedIds = (response as? AnswerResponse.MultipleChoice)?.selectedOptionIds.orEmpty()
            MultipleAnswerField(
                options = question.options,
                selectedIds = selectedIds,
                pickLimit = question.pickLimit,
                isFull = question.isPickLimitReached(selectedIds),
                enabled = enabled,
                onToggle = { optionId, checked ->
                    val next = question.toggledPicks(selectedIds, optionId, checked)
                    if (next != selectedIds) onResponseChange(AnswerResponse.MultipleChoice(next))
                },
                modifier = modifier,
            )
        }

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
    pickLimit: Int?,
    isFull: Boolean,
    enabled: Boolean,
    onToggle: (optionId: String, checked: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (enabled) {
            Text(
                text = if (pickLimit != null) {
                    "Pilih $pickLimit jawaban (${selectedIds.size}/$pickLimit dipilih)"
                } else {
                    "Pilih semua jawaban yang benar"
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondaryLight,
            )
        }
        options.forEachIndexed { index, option ->
            val checked = option.id in selectedIds
            // A full hand blocks the rest until one is unticked; a ticked option stays tappable to untick it.
            val optionEnabled = enabled && (checked || !isFull)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (enabled && !optionEnabled) 0.5f else 1f)
                    .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .background(if (checked) Primary.copy(alpha = 0.08f) else Color.Transparent)
                    .border(
                        width = if (checked) 1.5.dp else 1.dp,
                        color = if (checked) Primary else DividerLight,
                        shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
                    )
                    .toggleable(
                        value = checked,
                        enabled = optionEnabled,
                        role = Role.Checkbox,
                        onValueChange = { onToggle(option.id, it) },
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OptionLetterBadge(letter = optionLetter(index), selected = checked, enabled = optionEnabled)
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
    Row(modifier = modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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

@Composable
private fun ShortTextField(
    value: String,
    enabled: Boolean,
    singleLine: Boolean,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 5,
        modifier = modifier.fillMaxWidth(),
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
    var text by remember(value) { mutableStateOf(value?.let { formatNumeric(it) } ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw
            onChange(raw.trim().replace(',', '.').toDoubleOrNull())
        },
        enabled = enabled,
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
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
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        left.forEachIndexed { index, leftOption ->
            var expanded by remember { mutableStateOf(false) }
            val selectedRightId = pairs[leftOption.id]
            val selectedRightText = right.find { it.id == selectedRightId }?.text
            val isPaired = selectedRightId != null

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS))
                    .border(
                        width = if (isPaired) 1.5.dp else 1.dp,
                        color = if (isPaired) Primary else DividerLight,
                        shape = RoundedCornerShape(Dimens.INPUT_CORNER_RADIUS),
                    )
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OptionLetterBadge(letter = optionLetter(index), selected = isPaired, enabled = enabled)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = leftOption.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimaryLight,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                ExposedDropdownMenuBox(
                    expanded = expanded && enabled,
                    onExpandedChange = { if (enabled) expanded = it },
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
    val itemsById = items.associateBy { it.id }
    val orderedIds = order.ifEmpty { items.map { it.id } }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        orderedIds.forEachIndexed { index, itemId ->
            val option = itemsById[itemId] ?: return@forEachIndexed
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blankIds.forEachIndexed { index, blankId ->
            OutlinedTextField(
                value = blanks[blankId].orEmpty(),
                onValueChange = { onBlankChange(blankId, it) },
                enabled = enabled,
                singleLine = true,
                label = { Text("Isian ${index + 1}") },
                modifier = Modifier.fillMaxWidth(),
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
