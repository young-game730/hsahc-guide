package com.zc.hsahcguide.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zc.hsahcguide.vm.AppViewModel

sealed interface Screen {
    data object Home : Screen
    data class Guides(val folderId: String? = null) : Screen
    data class GuideDetail(val id: String) : Screen
    data class Editor(val id: String? = null, val folderId: String? = null) : Screen
    data object Codex : Screen
    data class SeriesDetail(val id: String) : Screen
    data class ItemDetail(val id: String) : Screen
    data class ItemEditor(val id: String? = null, val seriesId: String? = null) : Screen
    data object Tables : Screen
    data class TableDetail(val id: String) : Screen
    data class TableEditor(val id: String? = null, val templateId: String? = null) : Screen
    data object Tools : Screen
    data class MergeCalc(val kind: String) : Screen
    data object IceCalc : Screen
    data object BuildCalc : Screen
    data object Mine : Screen
    data object Search : Screen
    data object Favorites : Screen
    data object MyContent : Screen
    data object Recents : Screen
    data object Backup : Screen
    data object Appearance : Screen
    data object Settings : Screen
    data class GlossaryDetail(val id: String) : Screen
}

enum class NavTab(val label: String, val icon: ImageVector, val screen: Screen) {
    Tables("数据表", Icons.Rounded.TableChart, Screen.Tables),
    Guides("攻略", Icons.AutoMirrored.Rounded.MenuBook, Screen.Guides()),
    Home("首页", Icons.Rounded.Home, Screen.Home),
    Codex("图鉴", Icons.Rounded.GridView, Screen.Codex),
    Mine("我的", Icons.Rounded.Person, Screen.Mine)
}

@Composable
fun GuideApp(vm: AppViewModel = viewModel()) {
    DemoTheme(vm.themeMode) {
        val context = LocalContext.current
        val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
        val screen = stack.last()
        val rootTab = when (screen) {
            Screen.Tables -> NavTab.Tables
            is Screen.Guides -> NavTab.Guides
            Screen.Home -> NavTab.Home
            Screen.Codex -> NavTab.Codex
            Screen.Mine -> NavTab.Mine
            else -> null
        }
        val pages = rememberSaveableStateHolder()
        var chooseTable by rememberSaveable { mutableStateOf(false) }
        fun pageKey(index: Int, route: Screen) = "$index:$route"
        fun back() {
            if (stack.size > 1) {
                pages.removeState(pageKey(stack.lastIndex, stack.last()))
                stack.removeAt(stack.lastIndex)
            }
        }
        BackHandler(enabled = stack.size > 1) { back() }
        fun openGuide(id: String) {
            if (vm.guide(id) != null) stack.add(Screen.GuideDetail(id))
            else Toast.makeText(context, "攻略不存在", Toast.LENGTH_SHORT).show()
        }

        fun openTerm(id: String) {
            if (vm.term(id) != null) stack.add(Screen.GlossaryDetail(id))
            else Toast.makeText(context, "术语不存在", Toast.LENGTH_SHORT).show()
        }

        fun openItem(id: String) {
            if (vm.item(id) != null) stack.add(Screen.ItemDetail(id))
            else Toast.makeText(context, "图鉴词条不存在，可能已被删除", Toast.LENGTH_SHORT).show()
        }

        fun openSeries(id: String) {
            if (vm.series(id) != null) stack.add(Screen.SeriesDetail(id))
            else Toast.makeText(context, "图鉴系列不存在", Toast.LENGTH_SHORT).show()
        }

        fun openTable(id: String) {
            if (vm.table(id) != null) stack.add(Screen.TableDetail(id))
            else Toast.makeText(context, "数据表不存在，可能已被删除", Toast.LENGTH_SHORT).show()
        }

        fun openLink(type: String, id: String, label: String) {
            when (type) {
                "guide" -> openGuide(id)
                "term" -> openTerm(id)
                "item" -> openItem(id)
                "series", "chain" -> openSeries(id)
                "table" -> openTable(id)
                else -> Toast.makeText(context, "未知链接：$type", Toast.LENGTH_SHORT).show()
            }
        }

        if (vm.loading) {
            LoadingScreen(vm.loadingText)
        } else {
            Box(Modifier.fillMaxSize()) {
                if (vm.backgroundImageId != null) {
                    val bgId = vm.backgroundImageId
                    if (bgId != null) {
                        GuideImageBox(
                            vm = vm,
                            imageId = bgId,
                            modifier = Modifier.fillMaxSize(),
                            maxPx = 1400,
                            contentScale = ContentScale.Crop
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = vm.backgroundDim / 100f))
                    )
                }
                Scaffold(
                    containerColor = if (vm.backgroundImageId != null) Color.Transparent else MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (rootTab != null) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                NavTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = rootTab == tab,
                                        onClick = {
                                            stack.clear()
                                            stack.add(tab.screen)
                                        },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        if (chooseTable) TableTemplatePicker(
                            onSelect = { chooseTable = false; stack.add(Screen.TableEditor(templateId = it)) },
                            onDismiss = { chooseTable = false }
                        )
                        pages.SaveableStateProvider(pageKey(stack.lastIndex, screen)) {
                        when (screen) {
                            Screen.Home -> HomeScreen(
                                vm = vm,
                                onSearch = { stack.add(Screen.Search) },
                                onGuide = ::openGuide,
                                onFolder = { stack.add(Screen.Guides(it)) },
                                onSeries = ::openSeries,
                                onDataTables = { stack.clear(); stack.add(Screen.Tables) },
                                onCodex = { stack.clear(); stack.add(Screen.Codex) },
                                onTools = { stack.add(Screen.Tools) },
                                onWriteGuide = { stack.add(Screen.Editor()) },
                                onNewTable = { chooseTable = true },
                                onNewItem = { stack.add(Screen.ItemEditor()) },
                                onMyContent = { stack.add(Screen.MyContent) },
                                onResumeDraft = { stack.add(Screen.Editor(id = it)) }
                            )

                            is Screen.Guides -> GuideBrowserScreen(
                                vm = vm,
                                folderId = screen.folderId,
                                onBack = if (screen.folderId == null) null else ::back,
                                onGuide = ::openGuide,
                                onSearch = { stack.add(Screen.Search) },
                                onNewGuide = { folderId -> stack.add(Screen.Editor(folderId = folderId)) },
                                onFolder = { stack.add(Screen.Guides(it)) }
                            )

                            is Screen.GuideDetail -> key(screen.id) {
                                val guide = vm.guide(screen.id)
                                GuideDetailScreen(
                                    vm = vm,
                                    guideId = screen.id,
                                    onBack = ::back,
                                    onEdit = { stack.add(Screen.Editor(screen.id, guide?.folderId)) },
                                    onLink = { type, id, label -> openLink(type, id, label) },
                                    onGuide = ::openGuide,
                                    onTerm = ::openTerm
                                )
                            }

                            is Screen.Editor -> key(screen.id, screen.folderId) {
                                GuideEditorScreen(
                                    vm = vm,
                                    guideId = screen.id,
                                    initialFolderId = screen.folderId,
                                    onBack = ::back,
                                    onSaved = { id ->
                                        stack.removeAt(stack.lastIndex)
                                        val top = stack.lastOrNull()
                                        if (top !is Screen.GuideDetail || top.id != id) {
                                            stack.add(Screen.GuideDetail(id))
                                        }
                                    }
                                )
                            }

                            Screen.Codex -> CodexHomeScreen(
                                vm = vm,
                                onItem = ::openItem,
                                onSeries = ::openSeries,
                                onNewItem = { stack.add(Screen.ItemEditor()) },
                                onSearch = { stack.add(Screen.Search) }
                            )

                            is Screen.SeriesDetail -> key(screen.id) {
                                ItemSeriesDetailScreen(
                                    vm = vm,
                                    seriesId = screen.id,
                                    onBack = ::back,
                                    onItem = ::openItem,
                                    onAddItem = { stack.add(Screen.ItemEditor(seriesId = screen.id)) }
                                )
                            }

                            is Screen.ItemDetail -> key(screen.id) {
                                val item = vm.item(screen.id)
                                ItemDetailScreen(
                                    vm = vm,
                                    itemId = screen.id,
                                    onBack = ::back,
                                    onEdit = { stack.add(Screen.ItemEditor(screen.id, item?.seriesId)) },
                                    onLink = { type, id, label -> openLink(type, id, label) },
                                    onSeries = ::openSeries,
                                    onGuide = ::openGuide
                                )
                            }

                            is Screen.ItemEditor -> key(screen.id, screen.seriesId) {
                                ItemEditorScreen(
                                    vm = vm,
                                    itemId = screen.id,
                                    initialSeriesId = screen.seriesId,
                                    onBack = ::back,
                                    onSaved = { id ->
                                        stack.removeAt(stack.lastIndex)
                                        val top = stack.lastOrNull()
                                        if (top !is Screen.ItemDetail || top.id != id) {
                                            stack.add(Screen.ItemDetail(id))
                                        }
                                    }
                                )
                            }

                            Screen.Tables -> TableListScreen(
                                vm = vm,
                                onTable = ::openTable,
                                onNew = { template -> stack.add(Screen.TableEditor(templateId = template)) },
                                onSearch = { stack.add(Screen.Search) }
                            )

                            is Screen.TableDetail -> key(screen.id) {
                                TableDetailScreen(
                                    vm = vm,
                                    tableId = screen.id,
                                    onBack = ::back,
                                    onEdit = { stack.add(Screen.TableEditor(id = screen.id)) },
                                    onGuide = ::openGuide,
                                    onDuplicate = { id -> stack.add(Screen.TableDetail(id)) }
                                )
                            }

                            is Screen.TableEditor -> key(screen.id, screen.templateId) {
                                TableEditorScreen(
                                    vm = vm,
                                    tableId = screen.id,
                                    templateId = screen.templateId,
                                    onBack = ::back,
                                    onSaved = { id ->
                                        stack.removeAt(stack.lastIndex)
                                        val top = stack.lastOrNull()
                                        if (top !is Screen.TableDetail || top.id != id) {
                                            stack.add(Screen.TableDetail(id))
                                        }
                                    }
                                )
                            }

                            Screen.Tools -> ToolsHomeScreen(
                                onItemCalc = { stack.add(Screen.MergeCalc("item")) },
                                onBeastCalc = { stack.add(Screen.MergeCalc("beast")) },
                                onIceCalc = { stack.add(Screen.IceCalc) },
                                onBuildCalc = { stack.add(Screen.BuildCalc) },
                                onBack = ::back
                            )

                            is Screen.MergeCalc -> key(screen.kind) {
                                MergeCalculatorScreen(vm = vm, kind = screen.kind, onBack = ::back)
                            }

                            Screen.IceCalc -> IceCalculatorScreen(onBack = ::back)
                            Screen.BuildCalc -> BuildCalculatorScreen(onBack = ::back)

                            Screen.Mine -> MineScreen(
                                vm = vm,
                                onMyContent = { stack.add(Screen.MyContent) },
                                onFavorites = { stack.add(Screen.Favorites) },
                                onRecents = { stack.add(Screen.Recents) },
                                onTools = { stack.add(Screen.Tools) },
                                onBackup = { stack.add(Screen.Backup) },
                                onAppearance = { stack.add(Screen.Appearance) },
                                onSettings = { stack.add(Screen.Settings) },
                                onTerm = ::openTerm
                            )

                            Screen.Search -> SearchScreen(
                                vm = vm,
                                onBack = ::back,
                                onGuide = ::openGuide,
                                onTerm = ::openTerm,
                                onItem = ::openItem,
                                onSeries = ::openSeries,
                                onTable = ::openTable
                            )

                            Screen.Favorites -> FavoritesScreen(
                                vm = vm,
                                onBack = ::back,
                                onGuide = ::openGuide,
                                onItem = ::openItem,
                                onTable = ::openTable
                            )

                            Screen.MyContent -> MyContentScreen(
                                vm = vm,
                                onBack = ::back,
                                onGuide = ::openGuide,
                                onTable = ::openTable,
                                onItem = ::openItem
                            )

                            Screen.Recents -> GuideCollectionScreen(
                                vm = vm,
                                title = "最近浏览",
                                guides = vm.recents,
                                onBack = ::back,
                                onGuide = ::openGuide
                            )

                            Screen.Backup -> BackupScreen(vm = vm, onBack = ::back)
                            Screen.Appearance -> AppearanceScreen(vm = vm, onBack = ::back)
                            Screen.Settings -> SettingsScreen(vm = vm, onBack = ::back)

                            is Screen.GlossaryDetail -> GlossaryDetailScreen(
                                vm = vm,
                                termId = screen.id,
                                onBack = ::back,
                                onGuide = ::openGuide
                            )
                        }
                        }
                    }
                }
            }
        }
    }
}