package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ProjectEntity
import com.example.data.model.ProjectStatus
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalBitmapImage
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.TextSecondary

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    onOpenProject: (String) -> Unit,
    onNewProject: () -> Unit,
    onRename: (String, String) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onExportArchive: (String) -> Unit,
    onImportArchive: (android.net.Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf("ALL") }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf("UPDATED") }
    var showSortMenu by remember { mutableStateOf(false) }

    var renameTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectEntity?>(null) }

    val archivePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportArchive(uri)
    }

    val filtered = remember(projects, selectedTab, query, sortBy) {
        val tabFiltered = when (selectedTab) {
            "DRAFTS" -> projects.filter { it.status == ProjectStatus.DRAFT }
            "EXPORTED" -> projects.filter { it.status == ProjectStatus.EXPORTED }
            else -> projects
        }
        val searched = if (query.isBlank()) tabFiltered else {
            tabFiltered.filter { it.title.contains(query, ignoreCase = true) }
        }
        when (sortBy) {
            "NAME" -> searched.sortedBy { it.title.lowercase() }
            "FRAMES" -> searched.sortedByDescending { it.frameCount }
            "FPS" -> searched.sortedByDescending { it.fps }
            else -> searched.sortedByDescending { it.updatedAt }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        ) {
            Text("My Projects", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = { searchOpen = !searchOpen }, modifier = Modifier.testTag("projects_search_button")) {
                Icon(if (searchOpen) Icons.Filled.Close else Icons.Filled.Search, contentDescription = "Search projects")
            }
            Box {
                IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("projects_sort_button")) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Sort projects")
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    DropdownMenuItem(text = { Text("Sort: Last Modified") }, onClick = { sortBy = "UPDATED"; showSortMenu = false })
                    DropdownMenuItem(text = { Text("Sort: Name (A-Z)") }, onClick = { sortBy = "NAME"; showSortMenu = false })
                    DropdownMenuItem(text = { Text("Sort: Frame Count") }, onClick = { sortBy = "FRAMES"; showSortMenu = false })
                    DropdownMenuItem(text = { Text("Sort: FPS") }, onClick = { sortBy = "FPS"; showSortMenu = false })
                }
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search animations...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("projects_search_input")
            )
        }

        // Filter Tabs matching reference (All / Drafts / Exported)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            listOf("ALL" to "All", "DRAFTS" to "Drafts", "EXPORTED" to "Exported").forEach { (key, label) ->
                val active = selectedTab == key
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) ElectricCyan.copy(alpha = 0.2f) else Color.Transparent)
                        .clickable { selectedTab = key }
                        .testTag("projects_tab_$key")
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) ElectricCyan else TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (filtered.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No projects found", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Create a new animation or import a .fcai archive.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { project ->
                    ProjectGridCard(
                        project = project,
                        onOpen = { onOpenProject(project.id) },
                        onRename = { renameTarget = project },
                        onDuplicate = { onDuplicate(project.id) },
                        onBackup = { onExportArchive(project.id) },
                        onDelete = { deleteTarget = project }
                    )
                }
            }
        }

        // Bottom Import / New Project buttons matching reference
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        ) {
            OutlinedButton(
                onClick = { archivePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(50.dp).testTag("projects_import_button")
            ) {
                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import")
            }
            GradientPrimaryButton(
                text = "New Project",
                leadingIcon = Icons.Filled.Add,
                onClick = onNewProject,
                height = 50.dp,
                modifier = Modifier.weight(1f),
                testTag = "projects_new_button"
            )
        }
    }

    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRename(target.id, newName)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete '${target.title}'?") },
            text = { Text("This permanently deletes all frames, layers, and local audio for this project.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(target.id)
                        deleteTarget = null
                    }
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete")
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ProjectGridCard(
    project: ProjectEntity,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onBackup: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    StudioCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("project_card_${project.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .background(Color.White)
            ) {
                LocalBitmapImage(
                    path = project.thumbnailPath,
                    contentDescription = project.title,
                    versionKey = project.updatedAt,
                    modifier = Modifier.fillMaxSize()
                )
                if (project.status == ProjectStatus.EXPORTED) {
                    StatusPill(
                        label = "Exported",
                        dotColor = StatusSuccess,
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    )
                }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "Project actions",
                            tint = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(2.dp)
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Open in Editor") }, onClick = { menuExpanded = false; onOpen() })
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menuExpanded = false; onRename() })
                        DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menuExpanded = false; onDuplicate() })
                        DropdownMenuItem(text = { Text("Backup (.fcai)") }, onClick = { menuExpanded = false; onBackup() })
                        DropdownMenuItem(
                            text = { Text("Delete", color = StatusError) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(project.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${project.frameCount}f • ${project.fps} FPS • ${project.aspectRatioLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}
