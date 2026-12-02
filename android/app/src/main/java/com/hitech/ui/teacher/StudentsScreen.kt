package com.hitech.ui.teacher

import com.hitech.ui.common.*
import com.hitech.ui.theme.B
import com.hitech.ui.theme.BDim
import com.hitech.ui.theme.BType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.hitech.utils.classLabel

@Composable
fun StudentsScreen(onAdd: () -> Unit, onOpen: (String) -> Unit, vm: StudentsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    BScreen("Students (${ui.total})") {
        Column(Modifier.fillMaxSize().padding(horizontal = BDim.gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(2.dp))
            BButton("+ Add student", onAdd, Modifier.fillMaxWidth())
            BField(ui.search, vm::onSearch, "Search", placeholder = "Name, username or roll no")
            if (ui.classes.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { BChip("All", ui.classFilter == null, { vm.onClassFilter(null) }, fill = B.c.blue) }
                    items(ui.classes) { c -> BChip("Class $c", ui.classFilter == c, { vm.onClassFilter(c) }, fill = B.c.blue) }
                }
            }
            Box(Modifier.weight(1f)) {
                when {
                    ui.loading -> LoadingBox()
                    ui.error != null && ui.items.isEmpty() -> ErrorBox(ui.error!!, vm::refresh)
                    ui.items.isEmpty() -> EmptyBox(
                        if (ui.search.isBlank() && ui.classFilter == null) "No students yet.\nTap + Add student." else "No students match your search."
                    )
                    else -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(ui.items, key = { _, x -> x.id }) { i, s ->
                            BCard(Modifier.rise(i), fill = B.c.surface, onClick = { onOpen(s.id) }, padding = 10.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        BText(s.fullName, style = BType.bodyBold, maxLines = 1)
                                        BLabel(s.classLabel())
                                    }
                                    if (!s.isActive) BTag("Disabled", B.c.red)
                                }
                            }
                        }
                        if (ui.items.size < ui.total) {
                            item {
                                LaunchedEffect(ui.items.size) { vm.loadMore() }
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingBox(Modifier.height(40.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
