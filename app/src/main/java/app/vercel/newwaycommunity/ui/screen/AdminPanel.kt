package app.vercel.newwaycommunity.ui.screen

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import app.vercel.newwaycommunity.R
import app.vercel.newwaycommunity.model.ArchivedLink
import app.vercel.newwaycommunity.model.Game
import app.vercel.newwaycommunity.model.GameLink
import app.vercel.newwaycommunity.model.NwcConstants
import app.vercel.newwaycommunity.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AdminAuthDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onAuthenticated: () -> Unit
) {
    val gateTicket by viewModel.gateTicket.collectAsState()
    val adminBusy by viewModel.adminBusy.collectAsState()
    val adminError by viewModel.adminError.collectAsState()

    var keyword by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = {
            if (!adminBusy) {
                viewModel.resetGateTicket()
                onDismiss()
            }
        },
        shape = RoundedCornerShape(28.dp),
        icon = {
            Icon(
                painter = painterResource(R.drawable.ic_outline_admin_panel_settings_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (gateTicket == null) "Acesso Administrativo" else "Entrar no Painel",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (gateTicket == null) {
                        "Etapa 1 de 2: Digite a palavra-chave de acesso."
                    } else {
                        "Etapa 2 de 2: Entre com seu e-mail e senha de administrador."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (gateTicket == null) {
                    OutlinedTextField(
                        value = keyword,
                        onValueChange = {
                            keyword = it
                            viewModel.clearAdminError()
                        },
                        label = { Text("Palavra-chave") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !adminBusy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { viewModel.submitAdminKeyword(keyword) }),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                } else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            viewModel.clearAdminError()
                        },
                        label = { Text("E-mail") },
                        singleLine = true,
                        enabled = !adminBusy,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            viewModel.clearAdminError()
                        },
                        label = { Text("Senha") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !adminBusy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            viewModel.signInAdmin(email, password, onAuthenticated)
                        }),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                }

                if (!adminError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = adminError.orEmpty(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !adminBusy,
                shape = CircleShape,
                onClick = {
                    if (gateTicket == null) {
                        viewModel.submitAdminKeyword(keyword)
                    } else {
                        viewModel.signInAdmin(email, password, onAuthenticated)
                    }
                }
            ) {
                if (adminBusy) {
                    LoadingIndicator(
                        modifier = Modifier.size(20.dp),
                        color = LocalContentColor.current
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (gateTicket == null) "Continuar" else "Desbloquear")
            }
        },
        dismissButton = {
            Row {
                if (gateTicket != null && !adminBusy) {
                    TextButton(onClick = { viewModel.resetGateTicket() }) {
                        Text("Voltar")
                    }
                }
                TextButton(
                    enabled = !adminBusy,
                    onClick = {
                        viewModel.resetGateTicket()
                        onDismiss()
                    }
                ) {
                    Text("Cancelar")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AdminPanelScreen(
    viewModel: MainViewModel,
    onBackToCatalog: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val allGames by viewModel.allGames.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    var isUserRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading) {
        if (!isLoading) isUserRefreshing = false
    }

    var searchTerm by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("Todas") }
    var gameToEdit by remember { mutableStateOf<Game?>(null) }
    var showGameForm by remember { mutableStateOf(false) }
    var gameToDelete by remember { mutableStateOf<Game?>(null) }

    val filteredAdminGames = remember(allGames, searchTerm, categoryFilter) {
        allGames.filter { g ->
            val matchesCat = categoryFilter == "Todas" || g.category.equals(categoryFilter, ignoreCase = true)
            val matchesQuery = searchTerm.isBlank() || g.name.contains(searchTerm.trim(), ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    if (showGameForm) {
        AdminGameFormDialog(
            viewModel = viewModel,
            existingGame = gameToEdit,
            onDismiss = {
                showGameForm = false
                gameToEdit = null
            }
        )
    }

    if (gameToDelete != null) {
        AlertDialog(
            onDismissRequest = { gameToDelete = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Excluir jogo?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text("Tem certeza que deseja excluir '${gameToDelete?.name}'? Essa ação não pode ser desfeita.")
            },
            confirmButton = {
                Button(
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val target = gameToDelete!!
                        viewModel.deleteGame(target.id) { ok ->
                            Toast.makeText(
                                context,
                                if (ok) "Jogo excluído." else "Erro ao excluir.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        gameToDelete = null
                    }
                ) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { gameToDelete = null }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Painel Admin", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${allGames.size} jogos no catálogo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToCatalog) {
                        Icon(
                            painter = painterResource(R.drawable.ic_outline_arrow_back_24),
                            contentDescription = "Voltar"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(
                            painterResource(R.drawable.ic_outline_logout_24),
                            contentDescription = "Sair do Admin",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    gameToEdit = null
                    showGameForm = true
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(painterResource(R.drawable.ic_outline_add_24), contentDescription = null) },
                text = { Text("Novo jogo") }
            )
        }
    ) { padding ->
        val pullToRefreshState = rememberPullToRefreshState()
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
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // Expressive Stats Grid
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NwcConstants.SECTIONS.forEach { sec ->
                        val count = allGames.count { it.category == sec }
                        AdminStatPill(
                            label = NwcConstants.SECTION_SHORT[sec] ?: sec,
                            value = count.toString()
                        )
                    }
                    AdminStatPill(
                        label = "Fixados",
                        value = allGames.count { it.pinned }.toString(),
                        highlighted = true
                    )
                }
            }

            // Search & Filter
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchTerm,
                        onValueChange = { searchTerm = it },
                        placeholder = { Text("Buscar no painel...") },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_outline_search_24), contentDescription = null) },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val filters = listOf("Todas") + NwcConstants.SECTIONS
                        filters.forEach { sec ->
                            FilterChip(
                                selected = categoryFilter == sec,
                                onClick = { categoryFilter = sec },
                                label = { Text(NwcConstants.SECTION_SHORT[sec] ?: sec) },
                                shape = CircleShape
                            )
                        }
                    }
                }
            }

            if (filteredAdminGames.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Nenhum jogo encontrado.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredAdminGames, key = { it.id }) { game ->
                    AdminGameRow(
                        game = game,
                        onPin = {
                            viewModel.togglePin(game) { ok ->
                                if (!ok) Toast.makeText(context, "Erro ao fixar.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onResend = {
                            viewModel.resendSocial(game) { res ->
                                val msg = when (res) {
                                    "ok" -> "Reenviado para Discord/Telegram!"
                                    "not_configured" -> "Webhook não configurado."
                                    else -> "Falha ao reenviar."
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDirect = {
                            viewModel.sendDirectDiscord(game) { res ->
                                val msg = when (res) {
                                    "ok" -> "Link direto enviado!"
                                    "no_direct_url" -> "Sem link direto cadastrado."
                                    "not_configured" -> "Webhook não configurado."
                                    else -> "Falha ao enviar."
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onEdit = {
                            gameToEdit = game
                            showGameForm = true
                        },
                        onDelete = { gameToDelete = game }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun AdminStatPill(label: String, value: String, highlighted: Boolean = false) {
    Surface(
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdminGameRow(
    game: Game,
    onPin: () -> Unit,
    onResend: () -> Unit,
    onDirect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            1.dp,
            if (game.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (game.iconUrl.isNotBlank()) {
                    AsyncImage(
                        model = game.iconUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painterResource(R.drawable.ic_outline_videogame_asset_24),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (game.pinned) {
                            Icon(
                                painterResource(R.drawable.ic_outline_keep_24),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = game.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = buildString {
                            append(NwcConstants.SECTION_SHORT[game.category] ?: game.category)
                            if (game.genre.isNotBlank()) append(" • ${game.genre}")
                            append(" • v${game.version.ifBlank { "1.0" }}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = onPin,
                    modifier = Modifier.size(36.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (game.pinned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (game.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(painterResource(R.drawable.ic_outline_keep_24), contentDescription = "Fixar", modifier = Modifier.size(17.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                FilledTonalIconButton(
                    onClick = onResend,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_outline_campaign_24), contentDescription = "Reenviar", modifier = Modifier.size(17.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                FilledTonalIconButton(
                    onClick = onDirect,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_outline_link_24), contentDescription = "Link Direto", modifier = Modifier.size(17.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                FilledTonalIconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_outline_edit_24), contentDescription = "Editar", modifier = Modifier.size(17.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                FilledTonalIconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Icon(painterResource(R.drawable.ic_outline_delete_24), contentDescription = "Excluir", modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AdminGameFormDialog(
    viewModel: MainViewModel,
    existingGame: Game?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val genreSuggestions by viewModel.genreSuggestions.collectAsState()

    var name by remember { mutableStateOf(existingGame?.name.orEmpty()) }
    var category by remember { mutableStateOf(existingGame?.category ?: NwcConstants.SECTIONS.first()) }
    var genre by remember { mutableStateOf(existingGame?.genre.orEmpty()) }
    var devBy by remember { mutableStateOf(existingGame?.devBy.orEmpty()) }
    var portBy by remember { mutableStateOf(existingGame?.portBy.orEmpty()) }
    var portStatus by remember { mutableStateOf(existingGame?.portStatus.orEmpty()) }
    var version by remember { mutableStateOf(existingGame?.version.orEmpty()) }
    var fileSize by remember { mutableStateOf(existingGame?.fileSize.orEmpty()) }
    var description by remember { mutableStateOf(existingGame?.description.orEmpty()) }
    var iconUrl by remember { mutableStateOf(existingGame?.iconUrl.orEmpty()) }
    var bannerUrl by remember { mutableStateOf(existingGame?.bannerUrl.orEmpty()) }
    var directUrl by remember { mutableStateOf(existingGame?.directUrl.orEmpty()) }

    val selectedArchs = remember {
        mutableStateListOf<String>().apply {
            addAll(existingGame?.architectures ?: emptyList())
        }
    }

    val linkNames = remember {
        mutableStateListOf<String>().apply {
            for (i in 0 until 4) {
                add(existingGame?.links?.getOrNull(i)?.name.orEmpty())
            }
        }
    }
    val linkUrls = remember {
        mutableStateListOf<String>().apply {
            for (i in 0 until 4) {
                add(existingGame?.links?.getOrNull(i)?.url.orEmpty())
            }
        }
    }
    var visibleLinks by remember {
        mutableStateOf((existingGame?.links?.size ?: 1).coerceIn(1, 4))
    }
    val archivedLinks = remember {
        mutableStateListOf<ArchivedLink>().apply {
            addAll(existingGame?.archivedLinks ?: emptyList())
        }
    }

    var isSaving by remember { mutableStateOf(false) }
    var ghStatus by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopAppBar(
                    title = {
                        Text(
                            if (existingGame != null) "Editar jogo" else "Novo jogo",
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        IconButton(enabled = !isSaving, onClick = onDismiss) {
                            Icon(painterResource(R.drawable.ic_outline_close_24), contentDescription = "Fechar")
                        }
                    },
                    actions = {
                        Button(
                            enabled = !isSaving,
                            shape = CircleShape,
                            onClick = {
                                if (name.isBlank()) {
                                    Toast.makeText(context, "Dê um nome pro jogo antes de salvar.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isSaving = true
                                val links = (0 until visibleLinks).mapNotNull { idx ->
                                    val u = linkUrls[idx].trim()
                                    if (u.isBlank()) null else GameLink(linkNames[idx].trim(), u)
                                }
                                val gamePayload = Game(
                                    id = existingGame?.id.orEmpty(),
                                    name = name.trim(),
                                    category = category,
                                    genre = genre.trim(),
                                    devBy = devBy.trim(),
                                    portBy = portBy.trim(),
                                    portStatus = portStatus,
                                    version = version.trim(),
                                    fileSize = fileSize.trim(),
                                    architectures = selectedArchs.toList(),
                                    description = description.trim(),
                                    iconUrl = iconUrl.trim(),
                                    bannerUrl = bannerUrl.trim(),
                                    directUrl = directUrl.trim(),
                                    links = links,
                                    archivedLinks = archivedLinks.toList(),
                                    pinned = existingGame?.pinned ?: false,
                                    createdAtMillis = existingGame?.createdAtMillis ?: System.currentTimeMillis()
                                )
                                viewModel.saveGame(gamePayload, existingGame) { ok, err ->
                                    isSaving = false
                                    if (ok) {
                                        Toast.makeText(context, "Jogo salvo com sucesso!", Toast.LENGTH_SHORT).show()
                                        onDismiss()
                                    } else {
                                        Toast.makeText(context, err ?: "Erro ao salvar.", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            if (isSaving) {
                                LoadingIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = LocalContentColor.current
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            } else {
                                Icon(painterResource(R.drawable.ic_outline_check_24), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Salvar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 120) name = it },
                        label = { Text("Nome do jogo *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )

                    Text("Seção", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NwcConstants.SECTIONS.forEach { sec ->
                            FilterChip(
                                selected = category == sec,
                                onClick = { category = sec },
                                label = { Text(NwcConstants.SECTION_SHORT[sec] ?: sec) },
                                shape = CircleShape
                            )
                        }
                    }

                    OutlinedTextField(
                        value = genre,
                        onValueChange = { if (it.length <= 120) genre = it },
                        label = { Text("Gênero (ex: Ação, FPS, RPG)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    if (genreSuggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            genreSuggestions.take(12).forEach { sug ->
                                FilterChip(
                                    selected = genre.equals(sug, ignoreCase = true),
                                    onClick = { genre = sug },
                                    label = { Text(sug, style = MaterialTheme.typography.labelSmall) },
                                    shape = CircleShape
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = version,
                            onValueChange = { if (it.length <= 60) version = it },
                            label = { Text("Versão") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        OutlinedTextField(
                            value = fileSize,
                            onValueChange = { if (it.length <= 60) fileSize = it },
                            label = { Text("Tamanho (MB/GB)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        )
                    }

                    Text("Arquitetura", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("32" to "32 bits", "64" to "64 bits").forEach { (key, label) ->
                            val active = key in selectedArchs
                            FilterChip(
                                selected = active,
                                onClick = {
                                    if (active) selectedArchs.remove(key) else selectedArchs.add(key)
                                },
                                label = { Text(label) },
                                shape = CircleShape
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = devBy,
                            onValueChange = { if (it.length <= 160) devBy = it },
                            label = { Text("Dev by") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        OutlinedTextField(
                            value = portBy,
                            onValueChange = { if (it.length <= 160) portBy = it },
                            label = { Text("Port by") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        )
                    }

                    Text("Status do Port", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("" to "Nenhum", "official" to "Official Port", "unofficial" to "Unofficial Port").forEach { (valKey, label) ->
                            FilterChip(
                                selected = portStatus == valKey,
                                onClick = { portStatus = valKey },
                                label = { Text(label) },
                                shape = CircleShape
                            )
                        }
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 1200) description = it },
                        label = { Text("Descrição (${description.length}/1200)") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )

                    OutlinedTextField(
                        value = iconUrl,
                        onValueChange = { iconUrl = it },
                        label = { Text("URL do Ícone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    OutlinedTextField(
                        value = bannerUrl,
                        onValueChange = { bannerUrl = it },
                        label = { Text("URL do Banner") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )
                    OutlinedTextField(
                        value = directUrl,
                        onValueChange = { directUrl = it },
                        label = { Text("URL de Download Direto (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Links de Download (Máx. 4)", style = MaterialTheme.typography.titleSmall)
                        if (linkUrls[0].contains("github.com", ignoreCase = true)) {
                            FilledTonalButton(
                                onClick = {
                                    ghStatus = "Buscando última Release no GitHub..."
                                    viewModel.fetchGithubRelease(linkUrls[0]) { info ->
                                        if (info != null) {
                                            version = info.version
                                            if (fileSize.isBlank() && !info.fileSize.isNullOrBlank()) {
                                                fileSize = info.fileSize
                                            }
                                            ghStatus = "Preenchido: v${info.version}" + (info.fileSize?.let { " • $it" } ?: "")
                                        } else {
                                            ghStatus = "Sem Release pública encontrada."
                                        }
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_outline_refresh_24), contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ler GitHub", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    AnimatedVisibility(visible = !ghStatus.isNullOrBlank()) {
                        Text(
                            text = ghStatus.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    for (i in 0 until visibleLinks) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Link ${i + 1}", style = MaterialTheme.typography.labelLarge)
                                    Row {
                                        if (linkUrls[i].isNotBlank()) {
                                            IconButton(
                                                onClick = {
                                                    val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
                                                    archivedLinks.add(
                                                        ArchivedLink(
                                                            row = i + 1,
                                                            name = linkNames[i].trim(),
                                                            url = linkUrls[i].trim(),
                                                            archivedAt = nowIso
                                                        )
                                                    )
                                                    linkNames[i] = ""
                                                    linkUrls[i] = ""
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(painterResource(R.drawable.ic_outline_archive_24), contentDescription = "Guardar link", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (i > 0 && i == visibleLinks - 1) {
                                            IconButton(
                                                onClick = {
                                                    linkNames[i] = ""
                                                    linkUrls[i] = ""
                                                    visibleLinks--
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(painterResource(R.drawable.ic_outline_delete_24), contentDescription = "Remover linha", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = linkNames[i],
                                    onValueChange = { linkNames[i] = it },
                                    label = { Text("Nome (ex: MediaFire, GitHub)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = linkUrls[i],
                                    onValueChange = { linkUrls[i] = it },
                                    label = { Text("URL") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                        }
                    }

                    if (visibleLinks < 4) {
                        OutlinedButton(
                            onClick = { visibleLinks++ },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(painterResource(R.drawable.ic_outline_add_24), contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Adicionar outro link")
                        }
                    }

                    if (archivedLinks.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Links Guardados (${archivedLinks.size})", style = MaterialTheme.typography.titleSmall)
                        archivedLinks.toList().forEachIndexed { idx, arch ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Link ${arch.row}${if (arch.name.isNotBlank()) " • ${arch.name}" else ""}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Text(
                                            arch.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = {
                                        val rowIdx = (arch.row - 1).coerceIn(0, 3)
                                        if (visibleLinks <= rowIdx) visibleLinks = rowIdx + 1
                                        linkNames[rowIdx] = arch.name
                                        linkUrls[rowIdx] = arch.url
                                        archivedLinks.removeAt(idx)
                                    }) {
                                        Icon(painterResource(R.drawable.ic_outline_archive_24), contentDescription = "Restaurar")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
