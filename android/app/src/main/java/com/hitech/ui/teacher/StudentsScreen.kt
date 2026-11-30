package com.hitech.ui.teacher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hitech.ui.common.EmptyBox
import com.hitech.ui.common.ErrorBox
import com.hitech.ui.common.HiTechTopBar
import com.hitech.ui.common.LoadingBox
import com.hitech.utils.classLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentsScreen(onAdd: () -> Unit, onOpen: (String) -> Unit, vm: StudentsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    // Refresh whenever we come back (after add / edit / delete)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    Scaffold(
        topBar = { HiTechTopBar("Students (${ui.total})") },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = "Add student") }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            OutlinedTextField(
                value = ui.search,
                onValueChange = vm::onSearch,
                placeholder = { Text("Search name, username or roll no") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (ui.classes.isNotEmpty()) {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(ui.classFilter == null, { vm.onClassFilter(null) }, label = { Text("All") })
                    }
                    items(ui.classes) { c ->
                        FilterChip(ui.classFilter == c, { vm.onClassFilter(c) }, label = { Text("Class $c") })
                    }
                }
            }

            when {
                ui.loading -> LoadingBox()
                ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error!!, vm::refresh)
                ui.items.isEmpty() -> EmptyBox(
                    if (ui.search.isBlank() && ui.classFilter == null) "No students yet.\nTap + to add the first one."
                    else "No students match your search."
                )
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(ui.items, key = { it.id }) { s ->
                        ListItem(
                            headlineContent = { Text(s.fullName) },
                            supportingContent = { Text(s.classLabel()) },
                            trailingContent = {
                                if (!s.isActive) Text("Disabled", color = MaterialTheme.colorScheme.error)
                            },
                            modifier = Modifier.clickable { onOpen(s.id) },
                        )
                        HorizontalDivider()
                    }
                    if (ui.items.size < ui.total) {
                        item {
                            LaunchedEffect(ui.items.size) { vm.loadMore() }
                            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}
