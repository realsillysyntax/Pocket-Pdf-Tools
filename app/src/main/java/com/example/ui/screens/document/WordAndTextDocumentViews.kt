package com.example.ui.screens.document

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignJustify
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.document.DocumentFormat
import com.example.document.ParsedTextDocument
import com.example.document.ParsedWordDocument
import com.example.document.TextAlignOption
import com.example.document.TextMarkupDocumentEngine
import com.example.document.WordParagraph
import java.util.UUID

private val WORD_COLORS =
  listOf(
    "#1E1B18" to Color(0xFF1E1B18),
    "#1D4ED8" to Color(0xFF1D4ED8),
    "#DC2626" to Color(0xFFDC2626),
    "#047857" to Color(0xFF047857),
    "#7C3AED" to Color(0xFF7C3AED),
  )

@Composable
fun WordDocumentPane(
  doc: ParsedWordDocument,
  searchQuery: String,
  onDocChange: (ParsedWordDocument) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedParaId by remember(doc.title) { mutableStateOf<String?>(null) }
  var zoomScale by remember { mutableFloatStateOf(1f) }
  val selectedPara = doc.paragraphs.firstOrNull { it.id == selectedParaId }

  Column(modifier = modifier.fillMaxSize()) {
    // Zoom & Structure Bar
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Zoom ${(zoomScale * 100).toInt()}%",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Slider(
          value = zoomScale,
          onValueChange = { zoomScale = it },
          valueRange = 0.8f..1.75f,
          modifier = Modifier.weight(1f),
        )
        if (!doc.isReadOnly) {
          TextButton(
            onClick = {
              val newId = "p_${UUID.randomUUID().toString().take(8)}"
              val updated =
                doc.paragraphs +
                  WordParagraph(
                    id = newId,
                    text = "New paragraph",
                    fontSizeSp = 14f,
                  )
              onDocChange(doc.copy(paragraphs = updated))
              selectedParaId = newId
            },
            modifier = Modifier.testTag("word_add_paragraph_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Add Paragraph")
          }
        }
      }
    }

    // Inline formatting toolbar when a paragraph is selected and document is editable
    AnimatedVisibility(visible = !doc.isReadOnly && selectedPara != null) {
      if (selectedPara != null) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              FormatToggleChip(
                selected = selectedPara.isBold,
                icon = Icons.Rounded.FormatBold,
                label = "Bold",
                tag = "word_format_bold",
                onClick = {
                  updateParagraph(doc, selectedPara.id, onDocChange) {
                    it.copy(isBold = !it.isBold)
                  }
                },
              )
              FormatToggleChip(
                selected = selectedPara.isItalic,
                icon = Icons.Rounded.FormatItalic,
                label = "Italic",
                tag = "word_format_italic",
                onClick = {
                  updateParagraph(doc, selectedPara.id, onDocChange) {
                    it.copy(isItalic = !it.isItalic)
                  }
                },
              )
              FormatToggleChip(
                selected = selectedPara.isUnderline,
                icon = Icons.Rounded.FormatUnderlined,
                label = "Underline",
                tag = "word_format_underline",
                onClick = {
                  updateParagraph(doc, selectedPara.id, onDocChange) {
                    it.copy(isUnderline = !it.isUnderline)
                  }
                },
              )
              TextButton(
                onClick = {
                  updateParagraph(doc, selectedPara.id, onDocChange) {
                    it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(10f))
                  }
                },
                modifier = Modifier.testTag("word_font_smaller"),
              ) { Text("A-") }
              Text(
                text = "${selectedPara.fontSizeSp.toInt()}pt",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
              )
              TextButton(
                onClick = {
                  updateParagraph(doc, selectedPara.id, onDocChange) {
                    it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(32f))
                  }
                },
                modifier = Modifier.testTag("word_font_larger"),
              ) { Text("A+") }

              WORD_COLORS.forEach { (hex, color) ->
                Box(
                  modifier =
                    Modifier.size(28.dp)
                      .clip(CircleShape)
                      .background(color)
                      .border(
                        width = if (selectedPara.colorHex.equals(hex, true)) 2.5.dp else 1.dp,
                        color =
                          if (selectedPara.colorHex.equals(hex, true)) MaterialTheme.colorScheme.primary
                          else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                      )
                      .clickable {
                        updateParagraph(doc, selectedPara.id, onDocChange) {
                          it.copy(colorHex = hex)
                        }
                      }
                )
              }

              FormatToggleChip(
                selected = selectedPara.alignment == TextAlignOption.LEFT,
                icon = Icons.AutoMirrored.Rounded.FormatAlignLeft,
                label = "Align Left",
                tag = "word_align_left",
                onClick = {
                  updateParagraph(doc, selectedPara.id, onDocChange) {
                    it.copy(alignment = TextAlignOption.LEFT)
                  }
                },
              )
              FormatToggleChip(
                selected = selectedPara.alignment == TextAlignOption.CENTER,
                icon = Icons.Rounded.FormatAlignCenter,
                label = "Align Center",
                tag = "word_align_center",
                onClick = {
                  updateParagraph(doc, selectedPara.id, onDocChange) {
                    it.copy(alignment = TextAlignOption.CENTER)
                  }
                },
              )
              FormatToggleChip(
                selected = selectedPara.alignment == TextAlignOption.RIGHT,
                icon = Icons.AutoMirrored.Rounded.FormatAlignRight,
                label = "Align Right",
                tag = "word_align_right",
                onClick = {
                  updateParagraph(doc, selectedPara.id, onDocChange) {
                    it.copy(alignment = TextAlignOption.RIGHT)
                  }
                },
              )
              FormatToggleChip(
                selected = selectedPara.alignment == TextAlignOption.JUSTIFY,
                icon = Icons.Rounded.FormatAlignJustify,
                label = "Justify",
                tag = "word_align_justify",
                onClick = {
                  updateParagraph(doc, selectedPara.id, onDocChange) {
                    it.copy(alignment = TextAlignOption.JUSTIFY)
                  }
                },
              )
              if (doc.paragraphs.size > 1) {
                IconButton(
                  onClick = {
                    val remaining = doc.paragraphs.filterNot { it.id == selectedPara.id }
                    onDocChange(doc.copy(paragraphs = remaining))
                    selectedParaId = null
                  },
                  modifier = Modifier.size(48.dp).testTag("word_delete_paragraph"),
                ) {
                  Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete paragraph",
                    tint = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
          }
        }
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxSize().padding(12.dp).widthIn(max = 700.dp),
      ) {
        LazyColumn(
          modifier = Modifier.fillMaxSize().testTag("word_paragraph_list"),
          contentPadding = PaddingValues(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          itemsIndexed(doc.paragraphs, key = { _, p -> p.id }) { idx, para ->
            val isEditingPara = !doc.isReadOnly && selectedParaId == para.id
            val parsedColor = parseSafeColor(para.colorHex, Color(0xFF1E1B18))
            val textAlign =
              when (para.alignment) {
                TextAlignOption.LEFT -> TextAlign.Start
                TextAlignOption.CENTER -> TextAlign.Center
                TextAlignOption.RIGHT -> TextAlign.End
                TextAlignOption.JUSTIFY -> TextAlign.Justify
              }
            if (isEditingPara) {
              OutlinedTextField(
                value = para.text,
                onValueChange = { updatedText ->
                  updateParagraph(doc, para.id, onDocChange) { it.copy(text = updatedText) }
                },
                label = { Text("Paragraph ${idx + 1}") },
                modifier = Modifier.fillMaxWidth().testTag("word_paragraph_editor_$idx"),
                textStyle =
                  MaterialTheme.typography.bodyLarge.copy(
                    fontSize = (para.fontSizeSp * zoomScale).sp,
                    fontWeight = if (para.isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (para.isItalic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration =
                      if (para.isUnderline) TextDecoration.Underline else TextDecoration.None,
                    color = parsedColor,
                    textAlign = textAlign,
                  ),
              )
            } else {
              val displayText = highlightQuery(para.text, searchQuery)
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                      if (selectedParaId == para.id) Color(0xFFEEF2FF) else Color.Transparent
                    )
                    .clickable(enabled = !doc.isReadOnly) {
                      selectedParaId = para.id
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("word_paragraph_item_$idx")
              ) {
                Text(
                  text = displayText,
                  fontSize = (para.fontSizeSp * zoomScale).sp,
                  lineHeight = (para.fontSizeSp * zoomScale * 1.42f).sp,
                  fontWeight =
                    if (para.isBold || para.isHeading) FontWeight.Bold else FontWeight.Normal,
                  fontStyle = if (para.isItalic) FontStyle.Italic else FontStyle.Normal,
                  textDecoration =
                    if (para.isUnderline) TextDecoration.Underline else TextDecoration.None,
                  color = parsedColor,
                  textAlign = textAlign,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun TextMarkupDocumentPane(
  doc: ParsedTextDocument,
  searchQuery: String,
  onTextChange: (ParsedTextDocument) -> Unit,
  modifier: Modifier = Modifier,
) {
  var isPreviewMode by remember(doc.title, doc.format) {
    mutableStateOf(doc.format == DocumentFormat.HTML || doc.format == DocumentFormat.MD)
  }
  var showFindReplace by remember { mutableStateOf(false) }
  var findText by remember { mutableStateOf("") }
  var replaceText by remember { mutableStateOf("") }
  val undoHistory = remember(doc.title) { mutableStateListOf<String>() }
  val redoHistory = remember(doc.title) { mutableStateListOf<String>() }

  fun commitEdit(nextText: String) {
    if (nextText == doc.editableText) return
    undoHistory.add(doc.editableText)
    if (undoHistory.size > 40) undoHistory.removeAt(0)
    redoHistory.clear()
    onTextChange(doc.copy(editableText = nextText))
  }

  Column(modifier = modifier.fillMaxSize()) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        IconButton(
          enabled = undoHistory.isNotEmpty(),
          onClick = {
            if (undoHistory.isNotEmpty()) {
              redoHistory.add(doc.editableText)
              val prev = undoHistory.removeAt(undoHistory.lastIndex)
              onTextChange(doc.copy(editableText = prev))
            }
          },
          modifier = Modifier.size(48.dp).testTag("doc_undo_button"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
        }
        IconButton(
          enabled = redoHistory.isNotEmpty(),
          onClick = {
            if (redoHistory.isNotEmpty()) {
              undoHistory.add(doc.editableText)
              val next = redoHistory.removeAt(redoHistory.lastIndex)
              onTextChange(doc.copy(editableText = next))
            }
          },
          modifier = Modifier.size(48.dp).testTag("doc_redo_button"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
        }
        IconButton(
          onClick = { showFindReplace = !showFindReplace },
          modifier = Modifier.size(48.dp).testTag("doc_toggle_find_replace"),
        ) {
          Icon(Icons.Rounded.FindReplace, contentDescription = "Find and Replace")
        }
        Spacer(Modifier.weight(1f))
        if (doc.format == DocumentFormat.MD || doc.format == DocumentFormat.HTML || doc.format == DocumentFormat.RTF) {
          FilterChip(
            selected = isPreviewMode,
            onClick = { isPreviewMode = !isPreviewMode },
            leadingIcon = {
              Icon(
                if (isPreviewMode) Icons.Rounded.Edit else Icons.Rounded.Preview,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = { Text(if (isPreviewMode) "Edit Source" else "Preview") },
            modifier = Modifier.testTag("doc_preview_toggle"),
          )
        }
      }
    }

    AnimatedVisibility(visible = showFindReplace) {
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = findText,
              onValueChange = { findText = it },
              label = { Text("Find") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("doc_find_input"),
            )
            OutlinedTextField(
              value = replaceText,
              onValueChange = { replaceText = it },
              label = { Text("Replace") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("doc_replace_input"),
            )
            Button(
              enabled = findText.isNotEmpty(),
              onClick = {
                if (findText.isNotEmpty() && doc.editableText.contains(findText)) {
                  commitEdit(doc.editableText.replace(findText, replaceText))
                }
              },
              modifier = Modifier.testTag("doc_replace_all_button"),
            ) {
              Text("Replace")
            }
          }
        }
      }
    }

    val effectiveQuery = searchQuery.ifBlank { findText }
    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp)) {
      if (isPreviewMode && (doc.format == DocumentFormat.HTML || doc.format == DocumentFormat.MD)) {
        val rendered =
          remember(doc.editableText, doc.format) {
            if (doc.format == DocumentFormat.HTML) {
              TextMarkupDocumentEngine.extractReadableHtmlText(doc.editableText)
            } else {
              doc.editableText
            }
          }
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color.White,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxSize(),
        ) {
          Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (doc.format == DocumentFormat.MD) {
              rendered.lines().forEach { rawLine ->
                val line = rawLine.trimEnd()
                when {
                  line.startsWith("# ") ->
                    Text(
                      text = highlightQuery(line.removePrefix("# "), effectiveQuery),
                      style = MaterialTheme.typography.headlineSmall,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFF1E1B18),
                    )
                  line.startsWith("## ") ->
                    Text(
                      text = highlightQuery(line.removePrefix("## "), effectiveQuery),
                      style = MaterialTheme.typography.titleLarge,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFF1E1B18),
                    )
                  line.startsWith("### ") ->
                    Text(
                      text = highlightQuery(line.removePrefix("### "), effectiveQuery),
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.SemiBold,
                      color = Color(0xFF1E1B18),
                    )
                  line.startsWith("- ") || line.startsWith("* ") ->
                    Text(
                      text = highlightQuery("• " + line.drop(2), effectiveQuery),
                      style = MaterialTheme.typography.bodyLarge,
                      color = Color(0xFF1E1B18),
                    )
                  else ->
                    Text(
                      text = highlightQuery(line, effectiveQuery),
                      style = MaterialTheme.typography.bodyLarge,
                      color = Color(0xFF1E1B18),
                    )
                }
              }
            } else {
              Text(
                text = highlightQuery(rendered, effectiveQuery),
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFF1E1B18),
                lineHeight = 24.sp,
              )
            }
          }
        }
      } else {
        OutlinedTextField(
          value = doc.editableText,
          onValueChange = ::commitEdit,
          modifier = Modifier.fillMaxSize().testTag("text_document_editor"),
          textStyle =
            MaterialTheme.typography.bodyLarge.copy(
              fontFamily =
                if (doc.format == DocumentFormat.HTML || doc.format == DocumentFormat.MD) {
                  FontFamily.Monospace
                } else {
                  FontFamily.Default
                },
              lineHeight = 23.sp,
            ),
        )
      }
    }

    HorizontalDivider()
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val lineCount = remember(doc.editableText) { doc.editableText.lines().size }
      Text(
        text = "${doc.editableText.length} chars • $lineCount lines",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "Encoding: ${doc.encodingName}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun FormatToggleChip(
  selected: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tag: String,
  onClick: () -> Unit,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = {
      Icon(
        imageVector = icon,
        contentDescription = label,
        modifier = Modifier.size(18.dp),
      )
    },
    modifier = Modifier.testTag(tag),
  )
}

private fun updateParagraph(
  doc: ParsedWordDocument,
  paraId: String,
  onDocChange: (ParsedWordDocument) -> Unit,
  transform: (WordParagraph) -> WordParagraph,
) {
  val updated = doc.paragraphs.map { if (it.id == paraId) transform(it) else it }
  onDocChange(doc.copy(paragraphs = updated))
}

internal fun parseSafeColor(hex: String, fallback: Color): Color {
  return runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)
}

internal fun highlightQuery(text: String, query: String): androidx.compose.ui.text.AnnotatedString {
  if (query.isBlank()) return buildAnnotatedString { append(text) }
  return buildAnnotatedString {
    var cursor = 0
    val lower = text.lowercase()
    val qLower = query.lowercase()
    while (cursor < text.length) {
      val idx = lower.indexOf(qLower, cursor)
      if (idx < 0) {
        append(text.substring(cursor))
        break
      }
      if (idx > cursor) append(text.substring(cursor, idx))
      withStyle(SpanStyle(background = Color(0xFFFDE68A), color = Color(0xFF1E1B18), fontWeight = FontWeight.Bold)) {
        append(text.substring(idx, idx + query.length))
      }
      cursor = idx + query.length
    }
  }
}
