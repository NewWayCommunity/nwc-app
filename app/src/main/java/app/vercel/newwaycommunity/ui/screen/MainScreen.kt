package app.vercel.newwaycommunity.ui.screen

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.vercel.newwaycommunity.R
import app.vercel.newwaycommunity.model.Game
import app.vercel.newwaycommunity.model.NwcConstants
import app.vercel.newwaycommunity.util.UpdateUtil
import app.vercel.newwaycommunity.viewmodel.CatalogViewMode
import app.vercel.newwaycommunity.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val allGames by viewModel.allGames.collectAsState()
    val games by viewModel.filteredGames.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val currentSection by viewModel.currentSection.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedGenre by viewModel.selectedGenre.collectAsState()
    val sectionGenres by viewModel.sectionGenres.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isAdminActive by viewModel.isAdminActive.collectAsState()
    val pendingDeepLinkId by viewModel.pendingDeepLinkId.collectAsState()

    val gridState = rememberLazyGridState()
    var visibleItemsCount by remember { mutableStateOf(16) }

    val selectedThemeMode by viewModel.selectedThemeMode.collectAsState()
    val monetEnabled by viewModel.monetEnabled.collectAsState()

    var showUpdateDialog by remember { mutableStateOf(false) }
    var serverVersionName by remember { mutableStateOf("") }
    var serverChangelog by remember { mutableStateOf("") }
    var updateUrl by remember { mutableStateOf("") }

    var showAdminAuthDialog by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var selectedGameDetail by remember { mutableStateOf<Game?>(null) }
    var isSearchFocused by remember { mutableStateOf(false) }

    val isCalculatedDark = when (selectedThemeMode) {
        0 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }

    val view = LocalView.current
    SideEffect {
        val window = (context as? Activity)?.window
        if (window != null) {
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isCalculatedDark
        }
    }

    LaunchedEffect(Unit) {
        val currentVersionCode = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                ).longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).versionCode
            }
        } catch (_: Exception) { 1 }

        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://newwaycommunity.github.io/nwc-app/update.json")
                val connection = url.openConnection() as HttpURLConnection
                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val jsonObject = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    if (jsonObject.optInt("versionCode", 0) > currentVersionCode) {
                        serverVersionName = jsonObject.optString("version")
                        serverChangelog = jsonObject.optJSONObject("changelog")?.optString(Locale.getDefault().language).orEmpty()
                        updateUrl = jsonObject.optJSONArray("downloadSources")?.optJSONObject(0)?.optString("url").orEmpty()
                        if (updateUrl.isNotEmpty()) showUpdateDialog = true
                    }
                }
            } catch (_: Exception) {}
        }
    }

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = showAdminPanel) { showAdminPanel = false }
    BackHandler(enabled = !drawerState.isOpen && !showAdminPanel && (viewMode != CatalogViewMode.HOME || searchQuery.isNotBlank())) {
        if (searchQuery.isNotBlank()) {
            viewModel.setSearchQuery("")
        } else {
            viewModel.selectHome()
        }
    }

    LaunchedEffect(viewMode, currentSection, searchQuery, selectedGenre) {
        visibleItemsCount = 16
        if (games.isNotEmpty()) {
            gridState.scrollToItem(0)
        }
    }

    LaunchedEffect(allGames, pendingDeepLinkId) {
        val targetId = pendingDeepLinkId
        if (!targetId.isNullOrBlank() && allGames.isNotEmpty()) {
            val found = allGames.firstOrNull { it.id == targetId }
            if (found != null) {
                viewModel.selectSection(found.category)
                selectedGameDetail = found
            }
            viewModel.setPendingDeepLinkId(null)
        }
    }

    if (showAdminAuthDialog) {
        AdminAuthDialog(
            viewModel = viewModel,
            onDismiss = { showAdminAuthDialog = false },
            onAuthenticated = {
                showAdminAuthDialog = false
                showAdminPanel = true
            }
        )
    }

    if (selectedGameDetail != null) {
        val currentGame = selectedGameDetail!!
        GameDetailSheet(
            game = currentGame,
            isFavorite = currentGame.id in favorites,
            onDismiss = { selectedGameDetail = null },
            onFavoriteClick = { viewModel.toggleFavorite(currentGame.id) },
            onShareClick = {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    putExtra(Intent.EXTRA_TEXT, "${currentGame.name} — New Way Community\n${currentGame.shareUrl()}")
                    type = "text/plain"
                }
                context.startActivity(Intent.createChooser(sendIntent, "Compartilhar ${currentGame.name}"))
            },
            onOpenUrl = { url ->
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Exception) {
                    Toast.makeText(context, "Não foi possível abrir o link.", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showUpdateDialog) {
        var isDownloading by remember { mutableStateOf(false) }
        var progress by remember { mutableStateOf(0f) }

        AlertDialog(
            onDismissRequest = { if (!isDownloading) showUpdateDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Nova Atualização Disponível!", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Versão: $serverVersionName", style = MaterialTheme.typography.titleSmall)
                    if (serverChangelog.isNotEmpty()) {
                        Text("Novidades:", fontWeight = FontWeight.Bold)
                        Text(serverChangelog, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (isDownloading) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Baixando: ${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isDownloading,
                    shape = CircleShape,
                    onClick = {
                        isDownloading = true
                        scope.launch {
                            val apkFile = UpdateUtil.downloadApk(context, updateUrl) { prg -> progress = prg }
                            isDownloading = false
                            if (apkFile != null) {
                                UpdateUtil.installApk(context, apkFile)
                                showUpdateDialog = false
                            } else {
                                Toast.makeText(context, "Erro no download!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) { Text("Atualizar") }
            },
            dismissButton = {
                if (!isDownloading) {
                    TextButton(onClick = { showUpdateDialog = false }) { Text("Mais tarde") }
                }
            }
        )
    }

    val sectionIcons = remember {
        mapOf(
            "Jogos Android" to R.drawable.ic_outline_mobile_24,
            "GoldSrc Engine" to R.drawable.ic_baseline_xash_24,
            "Source Engine" to R.drawable.ic_baseline_source_24,
            "Apps Premium" to R.drawable.ic_outline_apps_24
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isCalculatedDark) {
            StarsEffectComponent(
                useDynamicColors = monetEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            )
        }

        AnimatedContent(
            targetState = showAdminPanel && isAdminActive,
            transitionSpec = {
                fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                    fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
            },
            label = "RootSwitch"
        ) { inAdmin ->
            if (inAdmin) {
                AdminPanelScreen(
                    viewModel = viewModel,
                    onBackToCatalog = { showAdminPanel = false },
                    onLogout = {
                        showAdminPanel = false
                        viewModel.logoutAdmin()
                    }
                )
            } else {
                MaterialExpressiveTheme(motionScheme = MotionScheme.standard()) {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(
                                modifier = Modifier.width(305.dp),
                                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                drawerShape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp),
                                windowInsets = WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Start + WindowInsetsSides.Top + WindowInsetsSides.Bottom
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 24.dp)
                                ) {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "New Way Community",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                                    )
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))

                                    Text(
                                        text = "Categorias",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                                    )

                                    NavigationDrawerItem(
                                        label = { Text("Início", style = MaterialTheme.typography.labelLarge) },
                                        icon = { Icon(painterResource(R.drawable.ic_outline_home_24), contentDescription = "Início") },
                                        selected = viewMode == CatalogViewMode.HOME && searchQuery.isBlank(),
                                        onClick = {
                                            viewModel.selectHome()
                                            scope.launch { drawerState.close() }
                                        },
                                        shape = CircleShape,
                                        colors = NavigationDrawerItemDefaults.colors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 2.dp)
                                    )

                                    NwcConstants.SECTIONS.forEach { section ->
                                        val count = allGames.count { it.category.equals(section, ignoreCase = true) }
                                        val isSelected = viewMode == CatalogViewMode.SECTION && currentSection == section && searchQuery.isBlank()
                                        NavigationDrawerItem(
                                            label = { Text(section, style = MaterialTheme.typography.labelLarge) },
                                            icon = {
                                                Icon(
                                                    painter = painterResource(sectionIcons[section] ?: R.drawable.ic_outline_folder_24),
                                                    contentDescription = section,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            },
                                            badge = {
                                                if (count > 0) {
                                                    Badge(
                                                        containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                                    ) {
                                                        Text(count.toString())
                                                    }
                                                }
                                            },
                                            selected = isSelected,
                                            onClick = {
                                                viewModel.selectSection(section)
                                                scope.launch { drawerState.close() }
                                            },
                                            shape = CircleShape,
                                            colors = NavigationDrawerItemDefaults.colors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                        )
                                    }

                                    NavigationDrawerItem(
                                        label = { Text("Favoritos", style = MaterialTheme.typography.labelLarge) },
                                        icon = { Icon(painterResource(R.drawable.ic_outline_favorite_24), contentDescription = "Favoritos") },
                                        badge = {
                                            if (favorites.isNotEmpty()) {
                                                Badge { Text(favorites.size.toString()) }
                                            }
                                        },
                                        selected = viewMode == CatalogViewMode.FAVORITES,
                                        onClick = {
                                            viewModel.selectFavorites()
                                            scope.launch { drawerState.close() }
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 2.dp)
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))

                                    Text(
                                        text = "Comunidade",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                                    )

                                    NavigationDrawerItem(
                                        label = { Text("Discord", style = MaterialTheme.typography.labelLarge) },
                                        icon = {
                                            Icon(
                                                painterResource(R.drawable.ic_baseline_discord_24),
                                                contentDescription = "Discord",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        selected = false,
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.DISCORD_INVITE_URL)))
                                            } catch (_: Exception) {}
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 2.dp)
                                    )
                                    NavigationDrawerItem(
                                        label = { Text("Telegram", style = MaterialTheme.typography.labelLarge) },
                                        icon = {
                                            Icon(
                                                painterResource(R.drawable.ic_baseline_telegram_24),
                                                contentDescription = "Telegram",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        selected = false,
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.TELEGRAM_URL)))
                                            } catch (_: Exception) {}
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 2.dp)
                                    )

                                    // Monetiza.link banner (hidden automatically if not loaded)
                                    MonetizaBannerCard(
                                        onClick = {
                                            try {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.MONETIZA_URL)))
                                            } catch (_: Exception) {}
                                        }
                                    )

                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Tema", style = MaterialTheme.typography.labelLarge)
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(3.dp),
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                val modes = listOf(
                                                    R.drawable.ic_outline_light_mode_24,
                                                    R.drawable.ic_outline_brightness_auto_24,
                                                    R.drawable.ic_outline_dark_mode_24
                                                )
                                                modes.forEachIndexed { index, iconRes ->
                                                    val isSelected = selectedThemeMode == index
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clickable { viewModel.setThemeMode(index) }
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                painter = painterResource(iconRes),
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp),
                                                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { viewModel.setMonetEnabled(!monetEnabled) }
                                                .padding(horizontal = 24.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Cores dinâmicas", style = MaterialTheme.typography.labelLarge)
                                            Switch(
                                                checked = monetEnabled,
                                                onCheckedChange = { viewModel.setMonetEnabled(it) }
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    FilledTonalButton(
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            if (isAdminActive) {
                                                showAdminPanel = true
                                            } else {
                                                showAdminAuthDialog = true
                                            }
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp)
                                    ) {
                                        Icon(painterResource(R.drawable.ic_outline_admin_panel_settings_24), contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(if (isAdminActive) "Abrir Painel Admin" else "Acesso Admin")
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "New Way Community • Jogos Android e Apps Premium",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp)
                                    )
                                }
                            }
                        }
                    ) {
                        MaterialExpressiveTheme(motionScheme = MotionScheme.expressive()) {
                            Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            // Website-style Title Bar: Menu + Search Bar + Favorites, plus Section Pills below (NO website logo, NO auth logo)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
                                tonalElevation = 2.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                        .padding(bottom = 8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                            Icon(painterResource(R.drawable.ic_outline_menu_24), contentDescription = "Menu")
                                        }

                                        // Compact Search Bar inside Title Bar (highlighted when focused, dimmed when disabled)
                                        val searchEnabled = isOnline && !isLoading
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .graphicsLayer { alpha = if (searchEnabled) 1f else 0.38f },
                                            shape = CircleShape,
                                            color = if (!searchEnabled) {
                                                MaterialTheme.colorScheme.surfaceContainer
                                            } else if (isSearchFocused) {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            border = BorderStroke(
                                                width = if (searchEnabled && isSearchFocused) 2.dp else 1.dp,
                                                color = if (searchEnabled && isSearchFocused) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                }
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_outline_search_24),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp),
                                                    tint = if (isSearchFocused) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                                Box(
                                                    modifier = Modifier.weight(1f),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    if (searchQuery.isEmpty()) {
                                                        Text(
                                                            text = "Buscar um jogo...",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    BasicTextField(
                                                        value = searchQuery,
                                                        onValueChange = { viewModel.setSearchQuery(it) },
                                                        enabled = isOnline && !isLoading,
                                                        singleLine = true,
                                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        ),
                                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                        keyboardActions = KeyboardActions(
                                                            onSearch = {
                                                                focusManager.clearFocus()
                                                                viewModel.trySecretAdminSearch(searchQuery) {
                                                                    showAdminAuthDialog = true
                                                                }
                                                            }
                                                        ),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .onFocusChanged { isSearchFocused = it.isFocused }
                                                    )
                                                }
                                                if (searchQuery.isNotEmpty()) {
                                                    IconButton(
                                                        onClick = { viewModel.setSearchQuery("") },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(R.drawable.ic_outline_close_24),
                                                            contentDescription = "Limpar",
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        IconButton(onClick = { viewModel.selectFavorites() }) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_outline_favorite_24),
                                                contentDescription = "Favoritos",
                                                tint = if (viewMode == CatalogViewMode.FAVORITES) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }

                                    // Section Pills inside Title Bar (Jogos Android, GoldSrc Engine, Source Engine, Apps Premium)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        NwcConstants.SECTIONS.forEach { section ->
                                            val selected = viewMode == CatalogViewMode.SECTION && currentSection == section && searchQuery.isBlank()
                                            FilterChip(
                                                selected = selected,
                                                onClick = { viewModel.selectSection(section) },
                                                label = { Text(section, style = MaterialTheme.typography.labelMedium) },
                                                leadingIcon = {
                                                    Icon(
                                                        painter = painterResource(sectionIcons[section] ?: R.drawable.ic_outline_folder_24),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                shape = CircleShape,
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { scaffoldPadding ->
                        val pullToRefreshState = rememberPullToRefreshState()
                        var isUserRefreshing by remember { mutableStateOf(false) }
                        LaunchedEffect(isLoading) {
                            if (!isLoading) isUserRefreshing = false
                        }
                        PullToRefreshBox(
                            isRefreshing = isUserRefreshing,
                            onRefresh = {
                                isUserRefreshing = true
                                viewModel.refreshCatalog(force = true)
                            },
                            state = pullToRefreshState,
                            indicator = {
                                PullToRefreshDefaults.LoadingIndicator(
                                    state = pullToRefreshState,
                                    isRefreshing = isUserRefreshing,
                                    modifier = Modifier.align(Alignment.TopCenter)
                                )
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(scaffoldPadding)
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
                        ) {
                            if (!isOnline) {
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    item {
                                        Column(modifier = Modifier.fillParentMaxSize()) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth()
                                                    .padding(24.dp),
                                                verticalArrangement = Arrangement.Center,
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_outline_wifi_off_24),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(64.dp),
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                Text(
                                                    text = "Sem conexão",
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = MaterialTheme.colorScheme.onBackground
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = "Verifique sua internet para carregar o catálogo.",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                            SiteFooter(
                                                onDiscordClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.DISCORD_INVITE_URL)))
                                                    } catch (_: Exception) {}
                                                },
                                                onTelegramClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.TELEGRAM_URL)))
                                                    } catch (_: Exception) {}
                                                }
                                            )
                                        }
                                    }
                                }
                            } else if (isLoading && !isUserRefreshing) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    ExpressiveLoadingBanner()
                                    LazyVerticalGrid(
                                        columns = GridCells.Adaptive(130.dp),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(6) { ShimmerGameCardItem() }
                                    }
                                }
                            } else if (viewMode == CatalogViewMode.HOME && searchQuery.isBlank()) {
                                // HOME SCREEN (matching website: Hero + Categories + Recent Releases Carousel)
                                val featured = remember(allGames) {
                                    allGames.firstOrNull { it.pinned && it.bannerUrl.isNotBlank() }
                                        ?: allGames.firstOrNull { it.pinned }
                                        ?: allGames.firstOrNull { it.bannerUrl.isNotBlank() }
                                        ?: allGames.firstOrNull()
                                }
                                val weekAgo = remember { System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L }
                                val recentPair = remember(allGames) {
                                    val byNew = allGames.sortedByDescending { it.createdAtMillis }
                                    val lastWeek = byNew.filter { it.createdAtMillis >= weekAgo }
                                    if (lastWeek.isNotEmpty()) {
                                        lastWeek.take(12) to "Publicados nos últimos 7 dias"
                                    } else {
                                        byNew.take(12) to "Últimos jogos publicados"
                                    }
                                }

                                if (allGames.isEmpty()) {
                                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                                        item {
                                            Column(modifier = Modifier.fillParentMaxSize()) {
                                                Box(
                                                    modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Text(
                                                            text = "Nenhum jogo publicado ainda.",
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            textAlign = TextAlign.Center
                                                        )
                                                        FilledTonalButton(
                                                            onClick = { viewModel.refreshCatalog(force = true) },
                                                            shape = CircleShape
                                                        ) {
                                                            Icon(painterResource(R.drawable.ic_outline_refresh_24), contentDescription = null)
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text("Atualizar")
                                                        }
                                                    }
                                                }
                                                SiteFooter(
                                                    onDiscordClick = {
                                                        try {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.DISCORD_INVITE_URL)))
                                                        } catch (_: Exception) {}
                                                    },
                                                    onTelegramClick = {
                                                        try {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.TELEGRAM_URL)))
                                                        } catch (_: Exception) {}
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(top = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(18.dp)
                                    ) {
                                        if (featured != null) {
                                            item {
                                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                                    HomeHeroCard(
                                                        game = featured,
                                                        onClick = { selectedGameDetail = featured }
                                                    )
                                                }
                                            }
                                        }

                                        item {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                NwcConstants.SECTIONS.forEach { sec ->
                                                    val secList = allGames.filter { it.category.equals(sec, ignoreCase = true) }
                                                    val genreNames = secList.mapNotNull { it.genre.trim().takeIf { g -> g.isNotEmpty() } }.distinct()
                                                    val sub = if (genreNames.isNotEmpty()) {
                                                        genreNames.take(4).joinToString(", ") + if (genreNames.size > 4) "…" else ""
                                                    } else {
                                                        "Explorar $sec"
                                                    }
                                                    HomeCategoryRow(
                                                        title = sec,
                                                        subtitle = sub,
                                                        count = secList.size,
                                                        iconRes = sectionIcons[sec] ?: R.drawable.ic_outline_folder_24,
                                                        onClick = { viewModel.selectSection(sec) }
                                                    )
                                                }
                                            }
                                        }

                                        item {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.ic_outline_schedule_24),
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Column {
                                                        Text(
                                                            text = "Lançamentos recentes",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = recentPair.second,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }

                                                LazyRow(
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    contentPadding = PaddingValues(end = 8.dp)
                                                ) {
                                                    items(recentPair.first, key = { it.id }) { game ->
                                                        GameCard(
                                                            game = game,
                                                            isFavorite = game.id in favorites,
                                                            onCardClick = { selectedGameDetail = game },
                                                            onFavoriteClick = { viewModel.toggleFavorite(game.id) },
                                                            modifier = Modifier.width(138.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        item {
                                            SiteFooter(
                                                onDiscordClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.DISCORD_INVITE_URL)))
                                                    } catch (_: Exception) {}
                                                },
                                                onTelegramClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.TELEGRAM_URL)))
                                                    } catch (_: Exception) {}
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (viewMode == CatalogViewMode.SECTION && sectionGenres.size > 1 && searchQuery.isBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = 16.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            sectionGenres.forEach { genre ->
                                                val selected = selectedGenre == genre
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { viewModel.setSelectedGenre(genre) },
                                                    label = { Text(genre, style = MaterialTheme.typography.labelMedium) },
                                                    shape = CircleShape,
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                )
                                            }
                                        }
                                    }

                                if (games.isEmpty()) {
                                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                                        item {
                                            Column(modifier = Modifier.fillParentMaxSize()) {
                                                Box(
                                                    modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Text(
                                                            text = if (viewMode == CatalogViewMode.FAVORITES) {
                                                                "Você ainda não favoritou nenhum jogo."
                                                            } else {
                                                                "Nenhum item encontrado."
                                                            },
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            textAlign = TextAlign.Center
                                                        )
                                                        FilledTonalButton(
                                                            onClick = { viewModel.refreshCatalog(force = true) },
                                                            shape = CircleShape
                                                        ) {
                                                            Icon(painterResource(R.drawable.ic_outline_refresh_24), contentDescription = null)
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text("Atualizar")
                                                        }
                                                    }
                                                }
                                                SiteFooter(
                                                    onDiscordClick = {
                                                        try {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.DISCORD_INVITE_URL)))
                                                        } catch (_: Exception) {}
                                                    },
                                                    onTelegramClick = {
                                                        try {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.TELEGRAM_URL)))
                                                        } catch (_: Exception) {}
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else if (viewMode == CatalogViewMode.SECTION && selectedGenre == "Todos" && searchQuery.isBlank()) {
                                    // Website-style line-by-line carousels per genre
                                    val recentlyUpdated = remember(games) {
                                        games.filter { it.isRecentlyLinkUpdated() }
                                            .sortedByDescending { it.linksUpdatedAtMillis }
                                    }
                                    val updatedIds = remember(recentlyUpdated) { recentlyUpdated.map { it.id }.toSet() }
                                    val pinnedGames = remember(games) { games.filter { it.pinned } }
                                    val genreGroups = remember(games, updatedIds) {
                                        val unpinned = games.filter { !it.pinned && it.id !in updatedIds }
                                        val map = LinkedHashMap<String, MutableList<Game>>()
                                        unpinned.forEach { g ->
                                            val genreName = g.genre.trim().ifBlank { "Outros" }
                                            map.getOrPut(genreName) { mutableListOf() }.add(g)
                                        }
                                        map.entries.sortedWith { a, b ->
                                            when {
                                                a.key == "Outros" -> 1
                                                b.key == "Outros" -> -1
                                                else -> a.key.compareTo(b.key, ignoreCase = true)
                                            }
                                        }
                                    }

                                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                        val viewportHeight = maxHeight
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState())
                                                .heightIn(min = viewportHeight),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 12.dp, bottom = 16.dp),
                                                verticalArrangement = Arrangement.spacedBy(20.dp)
                                            ) {
                                                if (recentlyUpdated.isNotEmpty()) {
                                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                                        GenreCarouselRow(
                                                            title = "Atualizados recentemente",
                                                            count = recentlyUpdated.size,
                                                            games = recentlyUpdated,
                                                            favorites = favorites,
                                                            iconRes = R.drawable.ic_outline_update_24,
                                                            onGameClick = { selectedGameDetail = it },
                                                            onFavoriteClick = { viewModel.toggleFavorite(it.id) }
                                                        )
                                                    }
                                                }
                                                if (pinnedGames.isNotEmpty()) {
                                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                                        GenreCarouselRow(
                                                            title = "Fixados",
                                                            count = pinnedGames.size,
                                                            games = pinnedGames,
                                                            favorites = favorites,
                                                            iconRes = R.drawable.ic_outline_keep_24,
                                                            onGameClick = { selectedGameDetail = it },
                                                            onFavoriteClick = { viewModel.toggleFavorite(it.id) }
                                                        )
                                                    }
                                                }
                                                genreGroups.forEach { (genreTitle, genreList) ->
                                                    key(genreTitle) {
                                                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                                            GenreCarouselRow(
                                                                title = genreTitle,
                                                                count = genreList.size,
                                                                games = genreList,
                                                                favorites = favorites,
                                                                onGameClick = { selectedGameDetail = it },
                                                                onFavoriteClick = { viewModel.toggleFavorite(it.id) }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            SiteFooter(
                                                onDiscordClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.DISCORD_INVITE_URL)))
                                                    } catch (_: Exception) {}
                                                },
                                                onTelegramClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.TELEGRAM_URL)))
                                                    } catch (_: Exception) {}
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    val limitedGames = games.take(visibleItemsCount)
                                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                        val viewportHeight = maxHeight
                                        val cols = ((maxWidth - 32.dp + 12.dp) / (138.dp + 12.dp))
                                            .toInt()
                                            .coerceAtLeast(2)
                                        val rows = remember(limitedGames, cols) { limitedGames.chunked(cols) }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState())
                                                .heightIn(min = viewportHeight),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 12.dp, bottom = 16.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                rows.forEach { rowGames ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 16.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                                                    ) {
                                                        rowGames.forEach { game ->
                                                            key(game.id) {
                                                                GameCard(
                                                                    game = game,
                                                                    isFavorite = game.id in favorites,
                                                                    onCardClick = { selectedGameDetail = game },
                                                                    onFavoriteClick = { viewModel.toggleFavorite(game.id) },
                                                                    modifier = Modifier
                                                                        .weight(1f)
                                                                        .widthIn(max = 152.dp)
                                                                )
                                                            }
                                                        }
                                                        repeat(cols - rowGames.size) {
                                                            Spacer(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .widthIn(max = 152.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                if (games.size > visibleItemsCount) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 8.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        FilledTonalButton(
                                                            onClick = { visibleItemsCount += 16 },
                                                            shape = CircleShape
                                                        ) {
                                                            Text("Mostrar Mais (${games.size - visibleItemsCount} restantes)")
                                                        }
                                                    }
                                                }
                                            }
                                            SiteFooter(
                                                onDiscordClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.DISCORD_INVITE_URL)))
                                                    } catch (_: Exception) {}
                                                },
                                                onTelegramClick = {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.TELEGRAM_URL)))
                                                    } catch (_: Exception) {}
                                                }
                                            )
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
            }
        }
    }
}
