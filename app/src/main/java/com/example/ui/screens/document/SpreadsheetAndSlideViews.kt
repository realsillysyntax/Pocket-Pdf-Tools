package com.example.ui.screens.document

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.document.ParsedPresentation
import com.example.document.ParsedSpreadsheet
import com.example.document.SlideData
import com.example.document.SlideTextElement
import com.example.document.SpreadsheetDocumentEngine
import java.util.UUID

@Composable
fun SpreadsheetDocumentPane(
  workbook: ParsedSpreadsheet,
  searchQuery: String,
  onWorkbookChange: (ParsedSpreadsheet) -> Unit,
  modifier: Modifier = Modifier,
) {
  var activeSheetIdx by remember(workbook.title) { mutableIntStateOf(0) }
  val safeIdx = activeSheetIdx.coerceIn(0, (workbook.sheets.size - 1).coerceAtLeast(0))
  val sheet = workbook.sheets.getOrNull(safeIdx) ?: return

  var selectedRow by remember(safeIdx) { mutableIntStateOf(0) }
  var selectedCol by remember(safeIdx) { mutableIntStateOf(0) }
  val selectedCell = sheet.cellAt(selectedRow, selectedCol)
  var cellDraft by remember(safeIdx, selectedRow, selectedCol) {
    mutableStateOf(selectedCell?.rawInput ?: "")
  }
  LaunchedEffect(selectedCell?.rawInput) {
    cellDraft = selectedCell?.rawInput ?: ""
  }

  Column(modifier = modifier.fillMaxSize()) {
    if (workbook.sheets.size > 1) {
      TabRow(selectedTabIndex = safeIdx) {
        workbook.sheets.forEachIndexed { idx, tab ->
          Tab(
            selected = idx == safeIdx,
            onClick = { activeSheetIdx = idx },
            text = { Text(tab.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("sheet_tab_$idx"),
          )
        }
      }
    }

    // Formula / Value Editor Bar & Row/Col buttons
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!workbook.isReadOnly) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = "${SpreadsheetDocumentEngine.colIndexToName(selectedCol)}${selectedRow + 1}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
            OutlinedTextField(
              value = cellDraft,
              onValueChange = { cellDraft = it },
              placeholder = { Text("Value or =SUM(A1:A5)") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("sheet_formula_input"),
            )
            Button(
              onClick = {
                onWorkbookChange(
                  SpreadsheetDocumentEngine.updateCell(
                    workbook = workbook,
                    sheetIndex = safeIdx,
                    row = selectedRow,
                    col = selectedCol,
                    newInput = cellDraft,
                  )
                )
              },
              modifier = Modifier.testTag("sheet_apply_cell_button"),
            ) {
              Icon(Icons.Rounded.Check, contentDescription = "Apply cell value", modifier = Modifier.size(18.dp))
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            TextButton(
              onClick = { onWorkbookChange(SpreadsheetDocumentEngine.addRow(workbook, safeIdx)) },
              modifier = Modifier.testTag("sheet_add_row_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Text("Row")
            }
            TextButton(
              enabled = sheet.rowCount > 1,
              onClick = {
                onWorkbookChange(SpreadsheetDocumentEngine.deleteLastRow(workbook, safeIdx))
                selectedRow = selectedRow.coerceAtMost((sheet.rowCount - 2).coerceAtLeast(0))
              },
              modifier = Modifier.testTag("sheet_del_row_button"),
            ) {
              Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
              Text("Row")
            }
            TextButton(
              onClick = { onWorkbookChange(SpreadsheetDocumentEngine.addColumn(workbook, safeIdx)) },
              modifier = Modifier.testTag("sheet_add_col_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Text("Col")
            }
            TextButton(
              enabled = sheet.colCount > 1,
              onClick = {
                onWorkbookChange(SpreadsheetDocumentEngine.deleteLastColumn(workbook, safeIdx))
                selectedCol = selectedCol.coerceAtMost((sheet.colCount - 2).coerceAtLeast(0))
              },
              modifier = Modifier.testTag("sheet_del_col_button"),
            ) {
              Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
              Text("Col")
            }
          }
        } else {
          Text(
            text = "Read-only preview (${workbook.format.shortBadge}) • Selected: ${SpreadsheetDocumentEngine.colIndexToName(selectedCol)}${selectedRow + 1} = ${selectedCell?.displayValue.orEmpty()}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // Horizontal + Vertical scrollable grid
    val horizScroll = rememberScrollState()
    val visibleCols = minOf(sheet.colCount, 26)
    val visibleRows = minOf(sheet.rowCount, 120)

    Box(modifier = Modifier.weight(1f).fillMaxWidth().horizontalScroll(horizScroll)) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("sheet_grid"),
        contentPadding = PaddingValues(8.dp),
      ) {
        item(key = "header_row") {
          Row {
            GridHeaderCell(text = "#", widthDp = 46)
            for (c in 0 until visibleCols) {
              GridHeaderCell(text = SpreadsheetDocumentEngine.colIndexToName(c), widthDp = 108)
            }
          }
        }
        items(visibleRows, key = { r -> "r_$r" }) { r ->
          Row {
            GridHeaderCell(text = "${r + 1}", widthDp = 46)
            for (c in 0 until visibleCols) {
              val cell = sheet.cellAt(r, c)
              val isSelected = r == selectedRow && c == selectedCol
              val matchesSearch =
                searchQuery.isNotBlank() &&
                  (cell?.displayValue?.contains(searchQuery, ignoreCase = true) == true)
              Box(
                modifier =
                  Modifier.width(108.dp)
                    .height(40.dp)
                    .background(
                      when {
                        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        matchesSearch -> Color(0xFFFEF3C7)
                        else -> Color.White
                      }
                    )
                    .border(
                      width = if (isSelected) 1.6.dp else 0.6.dp,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else Color(0xFFCBD5E1),
                    )
                    .clickable {
                      selectedRow = r
                      selectedCol = c
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("sheet_cell_${r}_${c}"),
                contentAlignment = Alignment.CenterStart,
              ) {
                Text(
                  text = cell?.displayValue.orEmpty(),
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFF1E1B18),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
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
private fun GridHeaderCell(text: String, widthDp: Int) {
  Box(
    modifier =
      Modifier.width(widthDp.dp)
        .height(34.dp)
        .background(Color(0xFFF1F5F9))
        .border(0.6.dp, Color(0xFFCBD5E1)),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = Color(0xFF334155),
    )
  }
}

@Composable
fun PresentationDocumentPane(
  deck: ParsedPresentation,
  searchQuery: String,
  onDeckChange: (ParsedPresentation) -> Unit,
  modifier: Modifier = Modifier,
) {
  var activeSlideIdx by remember(deck.title) { mutableIntStateOf(0) }
  val safeIdx = activeSlideIdx.coerceIn(0, (deck.slides.size - 1).coerceAtLeast(0))
  val slide = deck.slides.getOrNull(safeIdx) ?: return
  var selectedElementId by remember(safeIdx) { mutableStateOf<String?>(null) }

  Column(modifier = modifier.fillMaxSize()) {
    // Slide navigation strip
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              enabled = safeIdx > 0,
              onClick = { activeSlideIdx = safeIdx - 1 },
              modifier = Modifier.size(48.dp).testTag("slide_prev_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous slide")
            }
            Text(
              text = "Slide ${safeIdx + 1} / ${deck.slides.size}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            IconButton(
              enabled = safeIdx < deck.slides.lastIndex,
              onClick = { activeSlideIdx = safeIdx + 1 },
              modifier = Modifier.size(48.dp).testTag("slide_next_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next slide")
            }
          }
          if (!deck.isReadOnly) {
            TextButton(
              onClick = {
                val newElem =
                  SlideTextElement(
                    id = "el_${UUID.randomUUID().toString().take(8)}",
                    shapeIndex = 0,
                    paragraphIndex = slide.textElements.size,
                    text = "New slide text",
                    fontSizeSp = 15f,
                  )
                val nextSlide = slide.copy(textElements = slide.textElements + newElem)
                onDeckChange(updateSlideAt(deck, safeIdx, nextSlide))
                selectedElementId = newElem.id
              },
              modifier = Modifier.testTag("slide_add_text_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Text("Add Text")
            }
          }
        }

        LazyRow(
          contentPadding = PaddingValues(horizontal = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(deck.slides) { idx, item ->
            FilterChip(
              selected = idx == safeIdx,
              onClick = { activeSlideIdx = idx },
              label = { Text("Slide ${idx + 1}: ${item.title.take(14)}") },
              modifier = Modifier.testTag("slide_chip_$idx"),
            )
          }
        }
      }
    }

    // Active Slide Card
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (slide.textElements.isEmpty()) {
            Text(
              text = "(Slide ${slide.slideNumber} contains visual graphics / no plain text elements)",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFF64748B),
            )
          }
          slide.textElements.forEachIndexed { eIdx, element ->
            val isEditing = !deck.isReadOnly && selectedElementId == element.id
            if (isEditing) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  FilterChip(
                    selected = element.isBold,
                    onClick = {
                      onDeckChange(
                        updateSlideElement(deck, safeIdx, element.id) {
                          it.copy(isBold = !it.isBold)
                        }
                      )
                    },
                    label = { Icon(Icons.Rounded.FormatBold, contentDescription = "Bold", modifier = Modifier.size(16.dp)) },
                  )
                  FilterChip(
                    selected = element.isItalic,
                    onClick = {
                      onDeckChange(
                        updateSlideElement(deck, safeIdx, element.id) {
                          it.copy(isItalic = !it.isItalic)
                        }
                      )
                    },
                    label = { Icon(Icons.Rounded.FormatItalic, contentDescription = "Italic", modifier = Modifier.size(16.dp)) },
                  )
                  TextButton(onClick = {
                    onDeckChange(
                      updateSlideElement(deck, safeIdx, element.id) {
                        it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(10f))
                      }
                    )
                  }) { Text("A-") }
                  TextButton(onClick = {
                    onDeckChange(
                      updateSlideElement(deck, safeIdx, element.id) {
                        it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(34f))
                      }
                    )
                  }) { Text("A+") }
                  Spacer(Modifier.weight(1f))
                  if (slide.textElements.size > 1) {
                    IconButton(
                      onClick = {
                        val remaining = slide.textElements.filterNot { it.id == element.id }
                        onDeckChange(updateSlideAt(deck, safeIdx, slide.copy(textElements = remaining)))
                        selectedElementId = null
                      },
                      modifier = Modifier.size(48.dp),
                    ) {
                      Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove element", tint = MaterialTheme.colorScheme.error)
                    }
                  }
                }
                OutlinedTextField(
                  value = element.text,
                  onValueChange = { txt ->
                    onDeckChange(
                      updateSlideElement(deck, safeIdx, element.id) { it.copy(text = txt) }
                    )
                  },
                  modifier = Modifier.fillMaxWidth().testTag("slide_element_editor_$eIdx"),
                )
              }
            } else {
              val color = parseSafeColor(element.colorHex, Color(0xFF1E1B18))
              Text(
                text = highlightQuery(element.text, searchQuery),
                fontSize = element.fontSizeSp.sp,
                fontWeight = if (element.isBold || element.isTitle) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (element.isItalic) FontStyle.Italic else FontStyle.Normal,
                color = color,
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !deck.isReadOnly) { selectedElementId = element.id }
                    .padding(6.dp)
                    .testTag("slide_element_text_$eIdx"),
              )
            }
          }

          if (slide.images.isNotEmpty()) {
            HorizontalDivider()
            Text(
              text = "Embedded Slide Media (${slide.images.size})",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF475569),
            )
            slide.images.forEach { img ->
              val bmp = remember(img.name, img.bytes.size) {
                BitmapFactory.decodeByteArray(img.bytes, 0, img.bytes.size)
              }
              if (bmp != null) {
                Image(
                  bitmap = bmp.asImageBitmap(),
                  contentDescription = img.name,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(10.dp)),
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun updateSlideAt(
  deck: ParsedPresentation,
  slideIndex: Int,
  updatedSlide: SlideData,
): ParsedPresentation {
  val list = deck.slides.toMutableList()
  if (slideIndex in list.indices) list[slideIndex] = updatedSlide
  return deck.copy(slides = list)
}

private fun updateSlideElement(
  deck: ParsedPresentation,
  slideIndex: Int,
  elementId: String,
  transform: (SlideTextElement) -> SlideTextElement,
): ParsedPresentation {
  val slide = deck.slides.getOrNull(slideIndex) ?: return deck
  val nextElems = slide.textElements.map { if (it.id == elementId) transform(it) else it }
  return updateSlideAt(deck, slideIndex, slide.copy(textElements = nextElems))
}
