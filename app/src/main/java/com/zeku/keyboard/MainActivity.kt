package com.zeku.keyboard

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.provider.Settings
import android.transition.TransitionManager
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import java.net.URI

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private var currentTab = TAB_HOME

    private lateinit var tvTitle: TextView
    private lateinit var screenHome: View
    private lateinit var screenTheme: View
    private lateinit var screenShortcut: View
    private lateinit var screenAi: View

    private lateinit var navPill: View
    private lateinit var navHome: View
    private lateinit var navHomeIcon: ImageView
    private lateinit var navHomeLabel: TextView
    private lateinit var navTheme: View
    private lateinit var navThemeIcon: ImageView
    private lateinit var navThemeLabel: TextView
    private lateinit var navShortcut: View
    private lateinit var navShortcutIcon: ImageView
    private lateinit var navShortcutLabel: TextView
    private lateinit var navAi: View
    private lateinit var navAiIcon: ImageView
    private lateinit var navAiLabel: TextView

    private lateinit var aiBtnAdd: View
    private lateinit var aiBtnUsage: View
    private lateinit var aiListContainer: LinearLayout
    private lateinit var aiEmpty: View

    private lateinit var statusDesc: TextView
    private lateinit var statusPill: TextView
    private lateinit var btnStep1: TextView
    private lateinit var btnStep2: TextView
    private lateinit var cardPrefs: View
    private lateinit var cardTools: View
    private lateinit var cardFeedback: View
    private lateinit var cardDownloads: View

    private lateinit var optDark: View
    private lateinit var optLight: View
    private lateinit var optSystem: View
    private lateinit var themeStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(R.layout.activity_main)
        applySystemBars()

        currentTab = savedInstanceState?.getInt(STATE_TAB, TAB_HOME) ?: TAB_HOME

        bindViews()
        setupListeners()
        selectTab(currentTab, false)
        renderTheme()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        if (currentTab == TAB_AI) renderAiList()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, currentTab)
    }

    private fun bindViews() {
        tvTitle = findViewById(R.id.tvTitle)
        screenHome = findViewById(R.id.screenHome)
        screenTheme = findViewById(R.id.screenTheme)
        screenShortcut = findViewById(R.id.screenShortcut)
        screenAi = findViewById(R.id.screenAi)

        navPill = findViewById(R.id.navPill)
        navHome = findViewById(R.id.navHome)
        navHomeIcon = findViewById(R.id.navHomeIcon)
        navHomeLabel = findViewById(R.id.navHomeLabel)
        navTheme = findViewById(R.id.navTheme)
        navThemeIcon = findViewById(R.id.navThemeIcon)
        navThemeLabel = findViewById(R.id.navThemeLabel)
        navShortcut = findViewById(R.id.navShortcut)
        navShortcutIcon = findViewById(R.id.navShortcutIcon)
        navShortcutLabel = findViewById(R.id.navShortcutLabel)
        navAi = findViewById(R.id.navAi)
        navAiIcon = findViewById(R.id.navAiIcon)
        navAiLabel = findViewById(R.id.navAiLabel)

        aiBtnAdd = findViewById(R.id.aiBtnAdd)
        aiBtnUsage = findViewById(R.id.aiBtnUsage)
        aiListContainer = findViewById(R.id.aiListContainer)
        aiEmpty = findViewById(R.id.aiEmpty)

        statusDesc = findViewById(R.id.statusDesc)
        statusPill = findViewById(R.id.statusPill)
        btnStep1 = findViewById(R.id.btnStep1)
        btnStep2 = findViewById(R.id.btnStep2)
        cardPrefs = findViewById(R.id.cardPrefs)
        cardTools = findViewById(R.id.cardTools)
        cardFeedback = findViewById(R.id.cardFeedback)
        cardDownloads = findViewById(R.id.cardDownloads)

        optDark = findViewById(R.id.optDark)
        optLight = findViewById(R.id.optLight)
        optSystem = findViewById(R.id.optSystem)
        themeStatus = findViewById(R.id.themeStatus)
    }

    private fun setupListeners() {
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        navHome.setOnClickListener { selectTab(TAB_HOME, true) }
        navTheme.setOnClickListener { selectTab(TAB_THEME, true) }
        navShortcut.setOnClickListener { selectTab(TAB_SHORTCUT, true) }
        navAi.setOnClickListener { selectTab(TAB_AI, true) }

        aiBtnAdd.setOnClickListener {
            startActivity(Intent(this, ChooseAiPresetActivity::class.java))
        }
        aiBtnUsage.setOnClickListener { showUsageDialog() }

        btnStep1.setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        btnStep2.setOnClickListener {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
        cardPrefs.setOnClickListener {
            startActivity(Intent(this, PreferencesActivity::class.java))
        }
        cardDownloads.setOnClickListener {
            startActivity(
                Intent(this, PreferencesActivity::class.java)
                    .putExtra(PreferencesActivity.EXTRA_PAGE, PreferencesActivity.PAGE_DOWNLOADS)
            )
        }
        cardTools.setOnClickListener {
            startActivity(
                Intent(this, PreferencesActivity::class.java)
                    .putExtra(PreferencesActivity.EXTRA_PAGE, PreferencesActivity.PAGE_TOOLS)
            )
        }
        cardFeedback.setOnClickListener {
            startActivity(
                Intent(this, PreferencesActivity::class.java)
                    .putExtra(PreferencesActivity.EXTRA_PAGE, PreferencesActivity.PAGE_FEEDBACK)
            )
        }

        optDark.setOnClickListener { chooseTheme(Prefs.THEME_DARK) }
        optLight.setOnClickListener { chooseTheme(Prefs.THEME_LIGHT) }
        optSystem.setOnClickListener { chooseTheme(Prefs.THEME_SYSTEM) }
    }

    // ---------------------------------------------------------------- Navigasi

    private fun selectTab(tab: Int, animate: Boolean) {
        currentTab = tab
        if (animate) {
            TransitionManager.beginDelayedTransition(navPill as android.view.ViewGroup)
        }

        val home = tab == TAB_HOME
        val theme = tab == TAB_THEME
        val shortcut = tab == TAB_SHORTCUT
        val ai = tab == TAB_AI
        screenHome.visibility = if (home) View.VISIBLE else View.GONE
        screenTheme.visibility = if (theme) View.VISIBLE else View.GONE
        screenShortcut.visibility = if (shortcut) View.VISIBLE else View.GONE
        screenAi.visibility = if (ai) View.VISIBLE else View.GONE
        tvTitle.setText(
            when (tab) {
                TAB_THEME -> R.string.title_theme
                TAB_SHORTCUT -> R.string.title_shortcut
                TAB_AI -> R.string.title_ai
                else -> R.string.app_name
            }
        )

        styleNavItem(navHome, navHomeIcon, navHomeLabel, home)
        styleNavItem(navTheme, navThemeIcon, navThemeLabel, theme)
        styleNavItem(navShortcut, navShortcutIcon, navShortcutLabel, shortcut)
        styleNavItem(navAi, navAiIcon, navAiLabel, ai)

        if (ai) renderAiList()
    }

    private fun styleNavItem(item: View, icon: ImageView, label: TextView, active: Boolean) {
        item.background = if (active) {
            ContextCompat.getDrawable(this, R.drawable.bg_nav_active)
        } else {
            null
        }
        label.visibility = if (active) View.VISIBLE else View.GONE
        val tint = ContextCompat.getColor(this, if (active) R.color.fg else R.color.muted)
        icon.imageTintList = ColorStateList.valueOf(tint)
    }

    // ------------------------------------------------------------------- Tema

    private fun chooseTheme(value: String) {
        prefs.theme = value
        AppCompatDelegate.setDefaultNightMode(prefs.nightMode())
        renderTheme()
    }

    private fun renderTheme() {
        val selected = prefs.theme
        optDark.setBackgroundResource(optionBackground(selected == Prefs.THEME_DARK))
        optLight.setBackgroundResource(optionBackground(selected == Prefs.THEME_LIGHT))
        optSystem.setBackgroundResource(optionBackground(selected == Prefs.THEME_SYSTEM))

        val nameRes = when (selected) {
            Prefs.THEME_DARK -> R.string.theme_dark
            Prefs.THEME_LIGHT -> R.string.theme_light
            else -> R.string.theme_system
        }
        themeStatus.text = getString(R.string.theme_active, getString(nameRes))
    }

    private fun optionBackground(selected: Boolean): Int =
        if (selected) R.drawable.bg_opt_selected else R.drawable.bg_opt

    // -------------------------------------------------------------------- AI

    private fun renderAiList() {
        AiConnectionStore.loadAsync(this) {
            aiListContainer.removeAllViews()
            val list = AiConnectionStore.connections()
            val activeId = AiConnectionStore.active()?.id
            aiEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE

            for (conn in list) {
                val row = layoutInflater.inflate(R.layout.item_ai_connection, aiListContainer, false)
                val name = row.findViewById<TextView>(R.id.aiRowName)
                val pill = row.findViewById<TextView>(R.id.aiRowActivePill)
                val desc = row.findViewById<TextView>(R.id.aiRowDesc)
                val edit = row.findViewById<ImageButton>(R.id.aiRowEdit)
                val delete = row.findViewById<ImageButton>(R.id.aiRowDelete)

                name.text = conn.name
                val isActive = conn.id == activeId
                pill.visibility = if (isActive) View.VISIBLE else View.GONE
                // Custom AI: tampilkan host endpoint (beda-beda tiap koneksi). Preset lain: nama
                // presetnya saja sudah cukup jelas, karena endpoint semua koneksi preset itu sama.
                val preset = AiPresets.byId(conn.presetId)
                val secondary = if (preset.id == AiPresets.CUSTOM_ID) endpointHost(conn.endpoint) else preset.displayName
                desc.text = if (conn.model.isNotEmpty()) {
                    getString(R.string.ai_row_desc_fmt, conn.model, secondary)
                } else {
                    getString(R.string.ai_row_desc_no_model, secondary)
                }

                row.setOnClickListener {
                    if (!isActive) {
                        AiConnectionStore.setActive(conn.id)
                        AiConnectionStore.flush()
                        Toast.makeText(this, getString(R.string.toast_ai_activated, conn.name), Toast.LENGTH_SHORT).show()
                        renderAiList()
                    }
                }
                edit.setOnClickListener {
                    startActivity(Intent(this, AddAiActivity::class.java).putExtra(AddAiActivity.EXTRA_ID, conn.id))
                }
                delete.setOnClickListener { confirmDeleteAi(conn) }

                aiListContainer.addView(row)
            }
        }
    }

    private fun confirmDeleteAi(conn: AiConnection) {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_ai_delete_title)
            .setMessage(R.string.dialog_ai_delete_message)
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                AiConnectionStore.delete(conn.id)
                AiConnectionStore.flush()
                Toast.makeText(this, R.string.toast_ai_deleted, Toast.LENGTH_SHORT).show()
                renderAiList()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    /** Alamat endpoint dipendekkan jadi host saja (tanpa path/query) untuk pratinjau baris. */
    private fun endpointHost(endpoint: String): String {
        return try {
            val uri = URI(endpoint)
            uri.host ?: endpoint
        } catch (e: Exception) {
            endpoint
        }
    }

    /** Dialog "Cek penggunaan": berapa kali tiap AI dipakai di aplikasi ini, plus total gabungan. */
    private fun showUsageDialog() {
        AiConnectionStore.loadAsync(this) {
            val list = AiConnectionStore.connections()
            val message = if (list.isEmpty()) {
                getString(R.string.usage_empty)
            } else {
                val lines = list.joinToString("\n") { conn ->
                    getString(R.string.usage_row_fmt, conn.name, conn.usageCount)
                }
                lines + "\n\n" + getString(R.string.usage_total_fmt, AiConnectionStore.totalUsage())
            }
            AlertDialog.Builder(this)
                .setTitle(R.string.dialog_usage_title)
                .setMessage(message)
                .setPositiveButton(R.string.btn_close, null)
                .show()
        }
    }

    // ----------------------------------------------------------------- Status

    private fun refreshStatus() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val defaultIme = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD
        )
        val selected = defaultIme?.startsWith("$packageName/") == true

        when {
            enabled && selected -> {
                statusPill.setText(R.string.pill_on)
                statusPill.setBackgroundResource(R.drawable.bg_pill_on)
                statusPill.setTextColor(ContextCompat.getColor(this, R.color.on_inv))
                statusDesc.setText(R.string.status_on_desc)
            }
            enabled -> {
                statusPill.setText(R.string.pill_not_selected)
                statusPill.setBackgroundResource(R.drawable.bg_pill)
                statusPill.setTextColor(ContextCompat.getColor(this, R.color.muted))
                statusDesc.setText(R.string.status_not_selected_desc)
            }
            else -> {
                statusPill.setText(R.string.pill_off)
                statusPill.setBackgroundResource(R.drawable.bg_pill)
                statusPill.setTextColor(ContextCompat.getColor(this, R.color.muted))
                statusDesc.setText(R.string.status_off_desc)
            }
        }

        styleStepButton(btnStep1, enabled, R.string.btn_open)
        styleStepButton(btnStep2, selected, R.string.btn_choose)
    }

    private fun styleStepButton(button: TextView, done: Boolean, idleText: Int) {
        if (done) {
            button.setText(R.string.btn_done)
            button.setBackgroundResource(R.drawable.bg_btn_done)
            button.setTextColor(ContextCompat.getColor(this, R.color.fg))
        } else {
            button.setText(idleText)
            button.setBackgroundResource(R.drawable.bg_btn)
            button.setTextColor(ContextCompat.getColor(this, R.color.on_inv))
        }
    }

    companion object {
        private const val TAB_HOME = 0
        private const val TAB_THEME = 1
        private const val TAB_SHORTCUT = 2
        private const val TAB_AI = 3
        private const val STATE_TAB = "state_tab"
    }
}
