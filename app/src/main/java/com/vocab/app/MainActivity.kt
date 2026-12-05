package com.vocab.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

sealed class Route {
    object Main : Route()
    class Setup(val blocks: Set<String>) : Route()
    class Quiz(val session: Session) : Route()
    class Result(val res: SessionResult) : Route()
    class Detail(val id: String) : Route()
    object Settings : Route()
    object AddWord : Route()
    object Profile : Route()
    object Appearance : Route()
    object Onboarding : Route()
}

class MainActivity : ComponentActivity() {
    override fun onStop() {
        super.onStop()
        StreakWidget.refresh(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Data.load(this)
        Tts.init(this)
        Reminder.schedule(this)
        setContent {
            VocabTheme {
                Root()
            }
        }
    }
}

@Composable
fun Root() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var route by remember { mutableStateOf<Route>(if (Store.onboarded) Route.Main else Route.Onboarding) }
    val history = remember { ArrayList<Route>() }
    var tab by remember { mutableIntStateOf(0) }

    fun go(r: Route) {
        history.add(route)
        route = r
    }

    fun back() {
        route = if (history.isEmpty()) Route.Main else history.removeAt(history.lastIndex)
    }

    fun toast(s: String) {
        Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()
    }

    fun startLesson(modes: Set<Mode>, blocks: Set<String>, count: Int, src: Source, title: String) {
        val q = Quiz.build(modes, blocks, count, src)
        if (q.isEmpty()) {
            toast("Для этого урока нет подходящих слов. Попробуйте другой источник слов.")
        } else {
            go(Route.Quiz(Session(title, q)))
        }
    }

    fun startAuto(src: Source, title: String) {
        val all = Data.words.map { it.block }.toSet()
        val q = Quiz.lesson(all, src)
        if (q.isEmpty()) toast("Пока нечего повторять. Начните обычный урок.") else go(Route.Quiz(Session(title, q)))
    }

    fun startBlitz() {
        val q = Quiz.blitz(Data.words.map { it.block }.toSet())
        if (q.size < 4) toast("Слов пока мало для блица") else go(Route.Quiz(Session("Блиц", q, 60)))
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Store.setRemind(true)
        Reminder.schedule(ctx)
        if (!granted) toast("Без разрешения на уведомления напоминание не появится")
    }

    BackHandler(enabled = route !is Route.Main && route !is Route.Quiz) { back() }


    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(Store.exportBackup().toByteArray(Charsets.UTF_8)) }
                toast("Резервная копия сохранена в файл")
            } catch (e: Exception) { toast("Не удалось сохранить файл") }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val t = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().take(2_000_000).toByteArray().toString(Charsets.UTF_8) } ?: ""
                toast(if (Store.importBackup(t)) "Прогресс восстановлен" else "Это не файл резервной копии")
            } catch (e: Exception) { toast("Не удалось прочитать файл") }
        }
    }
    var cropBmp by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val b = decodeBitmap(ctx, uri)
            if (b != null) cropBmp = b else toast("Не удалось открыть фото")
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b ->
        if (b != null) cropBmp = b
    }
    cropBmp?.let { b ->
        CropDialog(b, onDone = { c ->
            if (saveAvatarBitmap(ctx, c)) { Store.setAvatar("photo"); Store.bumpPhoto() } else toast("Не удалось сохранить фото")
            cropBmp = null
        }, onCancel = { cropBmp = null })
    }

    androidx.compose.animation.Crossfade(
        targetState = route,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "route"
    ) { r ->
    when (r) {
        is Route.Main -> {
            Box(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = cs.background,
                bottomBar = {
                    NavigationBar(containerColor = cs.background) {
                        NavigationBarItem(
                            selected = tab == 0, onClick = { tab = 0 },
                            icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                            label = { Text("Сегодня") }
                        )
                        NavigationBarItem(
                            modifier = Modifier.tourTarget(5),
                            selected = tab == 1, onClick = { tab = 1 },
                            icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                            label = { Text("Темы") }
                        )
                        NavigationBarItem(
                            modifier = Modifier.tourTarget(6),
                            selected = tab == 2, onClick = { tab = 2 },
                            icon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            label = { Text("Словарь") }
                        )
                        NavigationBarItem(
                            modifier = Modifier.tourTarget(7),
                            selected = tab == 3, onClick = { tab = 3 },
                            icon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
                            label = { Text("Прогресс") }
                        )
                    }
                }
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    when (tab) {
                        0 -> HomeScreen(
                            onLesson = { startAuto(Source.SMART, "Урок") },
                            onReview = { startAuto(Source.REVIEW, "Повторение") },
                            onBlitz = { startBlitz() },
                            onSetup = { go(Route.Setup(emptySet())) },
                            onDetail = { go(Route.Detail(it)) },
                            onSettings = { go(Route.Settings) },
                            onProfile = { go(Route.Profile) }
                        )
                        1 -> ThemesScreen(
                            onOpen = { go(Route.Setup(it)) },
                            onLearn = {
                                val q = Quiz.lesson(it)
                                if (q.isEmpty()) toast("В этой теме пока нет слов") else go(Route.Quiz(Session("Урок", q)))
                            }
                        )
                        2 -> DictionaryScreen(
                            onDetail = { go(Route.Detail(it)) },
                            onAdd = { go(Route.AddWord) }
                        )
                        else -> ProgressScreen(
                            onDetail = { go(Route.Detail(it)) },
                            onFixMistakes = {
                                val modes = Quiz.WORD_MODES.toSet() + Mode.CARD
                                startLesson(modes, Data.words.map { it.block }.toSet(), 15, Source.MISTAKES, "Ошибки")
                            }
                        )
                    }
                }
            }
            TourOverlay(
                onLesson = { startAuto(Source.SMART, "Урок") },
                onOpen = { go(if (it == 0) Route.Profile else Route.Settings) }
            )
            }
        }

        is Route.Setup -> Box(Modifier.fillMaxSize()) {
            SetupScreen(
                preBlocks = r.blocks,
                onBack = { back() },
                onStart = { m, b, c, s, t -> startLesson(m, b, c, s, t) }
            )
        }

        is Route.Quiz -> Box(Modifier.fillMaxSize()) {
            QuizScreen(
                session = r.session,
                onFinish = { res ->
                    if (res.score > Store.blitzBest) Store.setBlitzBest(res.score)
                    route = Route.Result(res)
                },
                onClose = { back() }
            )
        }

        is Route.Result -> Box(Modifier.fillMaxSize()) {
            ResultScreen(
                res = r.res,
                onClose = { back() },
                onRetryWrong = { ids ->
                    val ws = ids.mapNotNull { Data.byId[it] }
                    val tests = ws.flatMap { w ->
                        listOfNotNull(Quiz.testFor(w, Quiz.WORD_MODES), Quiz.testFor(w, Quiz.WORD_MODES))
                    }.shuffled()
                    route = Route.Quiz(Session("Ошибки", tests))
                },
                onDetail = { go(Route.Detail(it)) },
                onNext = {
                    val all = Data.words.map { it.block }.toSet()
                    val q = Quiz.lesson(all)
                    if (q.isNotEmpty()) route = Route.Quiz(Session("Урок", q)) else back()
                }
            )
        }

        is Route.Detail -> Box(Modifier.fillMaxSize()) {
            DetailScreen(
                id = r.id,
                onBack = { back() },
                onLearn = { w -> go(Route.Quiz(Session(w.w, Quiz.forWord(w)))) }
            )
        }

        is Route.Settings -> Box(Modifier.fillMaxSize()) {
            SettingsScreen(
                onBack = { back() },
                onExportFile = { exportLauncher.launch("slova-backup.txt") },
                onImportFile = { importLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
                onReplayTour = { history.clear(); tab = 0; route = Route.Main; Tour.start() },
                onRemindChange = { on ->
                    if (!on) {
                        Store.setRemind(false)
                        Reminder.schedule(ctx)
                    } else if (Build.VERSION.SDK_INT >= 33 &&
                        ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        Store.setRemind(true)
                        Reminder.schedule(ctx)
                    }
                }
            )
            if (Tour.inner == 1) InnerTourBanner(1, { Tour.inner = -1; Tour.step = 2; back() })
        }

        is Route.AddWord -> Box(Modifier.fillMaxSize()) {
            AddWordScreen(onBack = { back() })
        }

        is Route.Profile -> Box(Modifier.fillMaxSize()) {
            if (Tour.inner == 0) BackHandler { }
            ProfileScreen(
                onBack = { back() },
                onSettings = { go(Route.Settings) },
                onAppearance = { go(Route.Appearance) },
                onPickPhoto = { photoLauncher.launch("image/*") },
                onCamera = { try { cameraLauncher.launch(null) } catch (e: Exception) { toast("Камера недоступна") } }
            )
            if (Tour.inner == 0) InnerTourBanner(0, { Tour.inner = -1; Tour.step = 1; back() })
        }

        is Route.Onboarding -> Box(Modifier.fillMaxSize()) {
            OnboardingScreen { trial ->
                route = Route.Main
                if (trial) Tour.start()
            }
        }

        is Route.Appearance -> Box(Modifier.fillMaxSize()) {
            AppearanceScreen(onBack = { back() })
        }
    }
    }
}
