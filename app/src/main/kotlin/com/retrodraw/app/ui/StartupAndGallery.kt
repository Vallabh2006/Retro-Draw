package com.retrodraw.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retrodraw.app.R
import com.retrodraw.core.export.ProjectSummary
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun StartupAnimationOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    var started by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "StartupAlpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.90f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "StartupScale"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(850L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(220, easing = FastOutSlowInEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha(alpha)
                    .scale(scale)
            ) {
                Image(
                    painter = painterResource(R.drawable.retro_logo),
                    contentDescription = "Retro Draw",
                    modifier = Modifier
                        .size(84.dp)
                        .clip(SharpCorner)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Retro Draw",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
                )
            }
        }
    }
}

@Composable
fun ProjectsGalleryScreen(
    summaries: List<ProjectSummary>,
    hasActiveCanvas: Boolean,
    onResumeCanvas: () -> Unit,
    onCreateNewDialog: () -> Unit,
    onOpenProject: (File) -> Unit,
    onDuplicateProject: (File) -> Unit,
    onRenameProject: (File, String) -> Unit,
    onDeleteProject: (File) -> Unit
) {
    var renameTarget by remember { mutableStateOf<ProjectSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectSummary?>(null) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.retro_logo),
                        contentDescription = "Retro Draw",
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CrispCorner)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Projects Gallery",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.extendedHighlight(MaterialTheme.colorScheme.primary, active = true)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasActiveCanvas) {
                        OutlinedButton(
                            onClick = onResumeCanvas,
                            shape = SharpCorner,
                            modifier = Modifier.height(38.dp).alwaysVisibleFocusRing()
                        ) {
                            Icon(Icons.Default.PlayArrow, "Resume Canvas", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Resume", maxLines = 1, softWrap = false)
                        }
                    }
                    Button(
                        onClick = onCreateNewDialog,
                        shape = SharpCorner,
                        modifier = Modifier.height(38.dp).alwaysVisibleFocusRing()
                    ) {
                        Icon(Icons.Default.Add, "New Canvas", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Canvas", maxLines = 1, softWrap = false)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (summaries.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No saved projects yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onCreateNewDialog, shape = SharpCorner) {
                            Text("Create First Canvas")
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 165.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(summaries, key = { it.file.absolutePath }) { item ->
                        Surface(
                            shape = SharpCorner,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .alwaysVisibleFocusRing()
                                .clickable { onOpenProject(item.file) }
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val thumb = item.thumbnail
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = item.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = "${item.width}×${item.height}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        IconButton(
                                            onClick = { onDuplicateProject(item.file) },
                                            modifier = Modifier.size(30.dp).alwaysVisibleFocusRing()
                                        ) {
                                            Icon(Icons.Default.ContentCopy, "Duplicate Project", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { renameTarget = item },
                                            modifier = Modifier.size(30.dp).alwaysVisibleFocusRing()
                                        ) {
                                            Icon(Icons.Default.Edit, "Rename Project", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { deleteTarget = item },
                                            modifier = Modifier.size(30.dp).alwaysVisibleFocusRing()
                                        ) {
                                            Icon(Icons.Default.Delete, "Delete Project", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            shape = SharpCorner,
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameProject(target.file, text)
                        renameTarget = null
                    },
                    shape = SharpCorner
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }, shape = SharpCorner) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            shape = SharpCorner,
            title = { Text("Delete Project") },
            text = { Text("Delete '${target.name}' permanently?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(target.file)
                        deleteTarget = null
                    },
                    shape = SharpCorner
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }, shape = SharpCorner) { Text("Cancel") }
            }
        )
    }
}
