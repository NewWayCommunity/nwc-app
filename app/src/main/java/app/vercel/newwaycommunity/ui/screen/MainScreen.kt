package app.vercel.newwaycommunity.ui.screen

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.vercel.newwaycommunity.R
import app.vercel.newwaycommunity.model.Game
import app.vercel.newwaycommunity.model.NwcConstants
import app.vercel.newwaycommunity.util.UpdateUtil
import app.vercel.newwaycommunity.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel, mediaPlayer: MediaPlayer) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val allGames by viewModel.allGames.collectAsState()
    val games by viewModel.filteredGames.collectAsState()
    val currentSection by viewModel.currentSection.collectAsState()
    val showFavoritesOnly by viewModel.showFavoritesOnly.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedGenre by viewModel.selectedGenre.collectAsState()
    val sectionGenres by viewModel.sectionGenres.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isAdminActive by viewModel.isAdminActive.collectAsState()

    val gridState = rememberLazyGridState()
    var visibleItemsCount by remember { mutableStateOf(10) }

    val selectedThemeMode by viewModel.selectedThemeMode.collectAsState()
    val monetEnabled by viewModel.monetEnabled.collectAsState()

    val sharedPreferences = remember { context.getSharedPreferences("nwc_settings", Context.MODE_PRIVATE) }
    var isMusicPlaying by remember { mutableStateOf(sharedPreferences.getBoolean("music_enabled", false)) }
    var starsEnabled by remember { mutableStateOf(sharedPreferences.getBoolean("stars_enabled", true)) }

    var showUpdateDialog by remember { mutableStateOf(false) }
    var serverVersionName by remember { mutableStateOf("") }
    var serverChangelog by remember { mutableStateOf("") }
    var updateUrl by remember { mutableStateOf("") }

    var showAdminAuthDialog by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var selectedGameDetail by remember { mutableStateOf<Game?>(null) }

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

    DisposableEffect(lifecycleOwner, isMusicPlaying) {
        val observer = LifecycleEventObserver { _, event ->
            try {
                if (event == Lifecycle.Event.ON_RESUME && isMusicPlaying && !mediaPlayer.isPlaying) mediaPlayer.start()
                if (event == Lifecycle.Event.ON_PAUSE && mediaPlayer.isPlaying) mediaPlayer.pause()
            } catch (_: Exception) {}
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = showAdminPanel) { showAdminPanel = false }

    LaunchedEffect(currentSection, showFavoritesOnly, searchQuery, selectedGenre) {
        visibleItemsCount = 10
        if (games.isNotEmpty()) {
            gridState.scrollToItem(0)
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

    Box(modifier = Modifier.fillMaxSize()) {
        if (isCalculatedDark && starsEnabled) {
            StarsEffectComponent()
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
                                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "New Way Community",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Hub de Jogos & Apps Premium",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))

                                val sectionIcons = mapOf(
                                    "Jogos Android" to Icons.Rounded.Smartphone,
                                    "GoldSrc Engine" to Icons.Rounded.Terminal,
                                    "Source Engine" to Icons.Rounded.SportsEsports,
                                    "Apps Premium" to Icons.Rounded.Apps
                                )

                                NwcConstants.SECTIONS.forEach { section ->
                                    val count = allGames.count { it.category.equals(section, ignoreCase = true) }
                                    val isSelected = !showFavoritesOnly && currentSection == section
                                    NavigationDrawerItem(
                                        label = { Text(section, style = MaterialTheme.typography.labelLarge) },
                                        icon = {
                                            Icon(
                                                imageVector = sectionIcons[section] ?: Icons.Rounded.Apps,
                                                contentDescription = section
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
                                    icon = { Icon(Icons.Rounded.Favorite, contentDescription = "Favoritos") },
                                    badge = {
                                        if (favorites.isNotEmpty()) {
                                            Badge { Text(favorites.size.toString()) }
                                        }
                                    },
                                    selected = showFavoritesOnly,
                                    onClick = {
                                        viewModel.selectFavorites()
                                        scope.launch { drawerState.close() }
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 2.dp)
                                )

                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))

                                // Expressive Theme Pill Selector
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
                                                Icons.Rounded.LightMode,
                                                Icons.Rounded.BrightnessAuto,
                                                Icons.Rounded.DarkMode
                                            )
                                            modes.forEachIndexed { index, icon ->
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
                                                            imageVector = icon,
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

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            starsEnabled = !starsEnabled
                                            sharedPreferences.edit().putBoolean("stars_enabled", starsEnabled).apply()
                                        }
                                        .padding(horizontal = 24.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Efeito espacial", style = MaterialTheme.typography.labelLarge)
                                    Switch(
                                        checked = starsEnabled,
                                        onCheckedChange = {
                                            starsEnabled = it
                                            sharedPreferences.edit().putBoolean("stars_enabled", it).apply()
                                        }
                                    )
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

                                Spacer(modifier = Modifier.height(12.dp))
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
                                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (isAdminActive) "Abrir Painel Admin" else "Acesso Admin")
                                }
                            }
                        }
                    }
                ) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            TopAppBar(
                                windowInsets = WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Horizontal + WindowInsetsSides.Top
                                ),
                                title = {
                                    Column {
                                        Text(
                                            text = if (showFavoritesOnly) "Favoritos" else currentSection,
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        if (!isLoading) {
                                            Text(
                                                text = "${games.size} itens",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                navigationIcon = {
                                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Menu")
                                    }
                                },
                                actions = {
                                    IconButton(onClick = {
                                        isMusicPlaying = !isMusicPlaying
                                        sharedPreferences.edit().putBoolean("music_enabled", isMusicPlaying).apply()
                                        try {
                                            if (isMusicPlaying) mediaPlayer.start() else mediaPlayer.pause()
                                        } catch (_: Exception) {}
                                    }) {
                                        Icon(
                                            imageVector = if (isMusicPlaying) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                                            contentDescription = "Música"
                                        )
                                    }
                                    IconButton(onClick = {
                                        try {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.WEBSITE_BASE_URL))
                                            )
                                        } catch (_: Exception) {}
                                    }) {
                                        Icon(Icons.Rounded.Language, contentDescription = "Site Oficial")
                                    }
                                    IconButton(onClick = {
                                        try {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(NwcConstants.DISCORD_INVITE_URL))
                                            )
                                        } catch (_: Exception) {}
                                    }) {
                                        Icon(
                                            painter = painterResource(R.drawable.discord_24px),
                                            contentDescription = "Discord"
                                        )
                                    }
                                    IconButton(onClick = {
                                        if (isAdminActive) {
                                            showAdminPanel = true
                                        } else {
                                            showAdminAuthDialog = true
                                        }
                                    }) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = "Admin",
                                            tint = if (isAdminActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.8f),
                                    titleContentColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    ) { scaffoldPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(scaffoldPadding)
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
                        ) {
                            // Search Bar (Expressive Pill)
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                enabled = isOnline && !isLoading,
                                placeholder = { Text("Buscar jogos, gêneros, devs...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                            Icon(Icons.Rounded.Clear, contentDescription = "Limpar")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = CircleShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.75f),
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            )

                            // Expressive Genre Chips
                            if (sectionGenres.size > 1 && searchQuery.isBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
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
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            )
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                if (!isOnline) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WifiOff,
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
                                } else if (isLoading) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        ExpressiveLoadingBanner()
                                        LazyVerticalGrid(
                                            columns = GridCells.Adaptive(320.dp),
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            items(6) { ShimmerGameCardItem() }
                                        }
                                    }
                                } else if (games.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = if (showFavoritesOnly) "Você ainda não favoritou nenhum jogo." else "Nenhum item encontrado.",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        FilledTonalButton(
                                            onClick = { viewModel.refreshCatalog() },
                                            shape = CircleShape
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Atualizar")
                                        }
                                    }
                                } else {
                                    val limitedGames = games.take(visibleItemsCount)
                                    LazyVerticalGrid(
                                        state = gridState,
                                        columns = GridCells.Adaptive(320.dp),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        items(limitedGames, key = { it.id }) { game ->
                                            GameCard(
                                                game = game,
                                                isFavorite = game.id in favorites,
                                                onCardClick = { selectedGameDetail = game },
                                                onFavoriteClick = { viewModel.toggleFavorite(game.id) }
                                            )
                                        }
                                        if (games.size > visibleItemsCount) {
                                            item(span = { GridItemSpan(maxCurrentLineSpan) }) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 16.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    FilledTonalButton(
                                                        onClick = { visibleItemsCount += 10 },
                                                        shape = CircleShape
                                                    ) {
                                                        Text("Mostrar Mais (${games.size - visibleItemsCount} restantes)")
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
