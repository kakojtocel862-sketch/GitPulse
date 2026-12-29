package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.GitHubBranch
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalDiffColors
import com.example.ui.theme.StatusAddedAccent
import com.example.ui.theme.StatusDeletedAccent
import com.example.ui.theme.StatusModifiedAccent
import com.example.util.DiffLine
import com.example.util.DiffLineKind

@Composable
fun GitPulseAvatar(
    avatarUrl: String?,
    fallbackText: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = fallbackText.take(2).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = fallbackText,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape),
            )
        }
    }
}

@Composable
fun ActiveBranchChip(
    branchName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(100.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("branch_selector_chip"),
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountTree,
                contentDescription = stringResource(R.string.branch_label),
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = branchName,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(accentColor.copy(alpha = 0.16f))
            .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(100.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
            ),
            color = accentColor,
            maxLines = 1,
        )
    }
}

fun changeStatusColor(status: String): Color = when (status.lowercase()) {
    "added", "add" -> StatusAddedAccent
    "removed", "deleted", "delete" -> StatusDeletedAccent
    else -> StatusModifiedAccent
}

@Composable
fun changeStatusLabel(status: String): String = when (status.lowercase()) {
    "added", "add" -> stringResource(R.string.commit_status_added)
    "removed", "deleted", "delete" -> stringResource(R.string.commit_status_deleted)
    else -> stringResource(R.string.commit_status_modified)
}

@Composable
fun DiffCodeView(
    lines: List<DiffLine>,
    modifier: Modifier = Modifier,
) {
    val diffColors = LocalDiffColors.current
    val horizontalScroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(16.dp),
            )
            .horizontalScroll(horizontalScroll)
            .padding(vertical = 8.dp),
    ) {
        lines.forEach { line ->
            val bg = when (line.kind) {
                DiffLineKind.ADDED -> diffColors.addedBg
                DiffLineKind.REMOVED -> diffColors.removedBg
                DiffLineKind.HEADER -> diffColors.headerBg
                DiffLineKind.CONTEXT -> Color.Transparent
            }
            val fg = when (line.kind) {
                DiffLineKind.ADDED -> diffColors.addedFg
                DiffLineKind.REMOVED -> diffColors.removedFg
                DiffLineKind.HEADER -> diffColors.headerFg
                DiffLineKind.CONTEXT -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .padding(horizontal = 12.dp, vertical = 2.5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val numberText = when (line.kind) {
                    DiffLineKind.ADDED -> line.newNumber?.toString() ?: ""
                    DiffLineKind.REMOVED -> line.oldNumber?.toString() ?: ""
                    DiffLineKind.CONTEXT -> line.newNumber?.toString() ?: line.oldNumber?.toString() ?: ""
                    DiffLineKind.HEADER -> "··"
                }
                Text(
                    text = numberText.padStart(3),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.5.sp,
                    ),
                    color = fg.copy(alpha = 0.65f),
                    modifier = Modifier.width(34.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = line.text.ifEmpty { " " },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    ),
                    color = fg,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchSelectorSheet(
    branches: List<GitHubBranch>,
    selectedBranch: String,
    defaultBranch: String,
    isCreating: Boolean,
    onSelectBranch: (String) -> Unit,
    onCreateBranch: (String, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateForm by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.branch_selector_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Surface(
                    onClick = { showCreateForm = !showCreateForm },
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_new_branch_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.branch_create_title),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.branch_create_title),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showCreateForm,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)),
                exit = fadeOut(),
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.branch_create_from, selectedBranch),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = newBranchName,
                            onValueChange = { newBranchName = it },
                            placeholder = { Text(stringResource(R.string.branch_create_placeholder)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("new_branch_name_input"),
                        )
                        Button(
                            onClick = {
                                onCreateBranch(newBranchName) { ok ->
                                    if (ok) {
                                        newBranchName = ""
                                        showCreateForm = false
                                        onDismiss()
                                    }
                                }
                            },
                            enabled = newBranchName.isNotBlank() && !isCreating,
                            shape = RoundedCornerShape(100.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("confirm_create_branch_button"),
                        ) {
                            if (isCreating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text(stringResource(R.string.branch_create_button))
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(branches, key = { it.name }) { branch ->
                    val isSelected = branch.name == selectedBranch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .clickable {
                                onSelectBranch(branch.name)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("branch_item_${branch.name}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (branch.protected) Icons.Rounded.Lock else Icons.Rounded.AccountTree,
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = branch.name,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (branch.name == defaultBranch) {
                                Text(
                                    text = stringResource(R.string.branch_default_tag),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
