
package com.smartcalendar.app

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.smartcalendar.app.data.local.database.DatabaseProvider
import com.smartcalendar.app.data.local.entity.NoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.PopupWindow

class NotesActivity : BaseActivity() {

    private lateinit var notesContainer: LinearLayout
    private lateinit var emptyState: LinearLayout

    private val noteColors = listOf(
        "#FFF0D9",
        "#E8E1FF",
        "#DDF5E8",
        "#FFE2E9",
        "#DFF1FF",
        "#FFF5CC"
    )

    private val noteDao by lazy {
        DatabaseProvider.getDatabase(applicationContext).noteDao()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notes)

        setupNotesWindowInsets()

        notesContainer = findViewById(R.id.notesContainer)
        emptyState = findViewById(R.id.layoutEmptyNotes)

        findViewById<View>(R.id.btnBack).setOnClickListener {
            finish()
        }

        findViewById<View>(R.id.btnAddNote).setOnClickListener {
            showNoteDialog()
        }

        observeNotes()
    }

    // Handle Status Bar and Navigation Bar Insets
    private fun setupNotesWindowInsets() {
        val root = findViewById<View>(R.id.notesRoot)

        val initialLeft = root.paddingLeft
        val initialTop = root.paddingTop
        val initialRight = root.paddingRight
        val initialBottom = root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                initialLeft + systemBars.left,
                initialTop + systemBars.top,
                initialRight + systemBars.right,
                initialBottom + systemBars.bottom
            )

            insets
        }

        ViewCompat.requestApplyInsets(root)
    }

    // Observe Notes from Room Database
    private fun observeNotes() {
        lifecycleScope.launch {
            noteDao.getAllNotes().collect { notes ->
                renderNotes(notes)
            }
        }
    }

    // Display Notes
    private fun renderNotes(notes: List<NoteEntity>) {

        notesContainer.removeAllViews()

        emptyState.visibility =
            if (notes.isEmpty()) View.VISIBLE else View.GONE

        notes.forEach { note ->
            notesContainer.addView(createNoteCard(note))
        }
    }

    // Create Note Card
    private fun createNoteCard(note: NoteEntity): View {

        val card = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(16),
                dp(14),
                dp(16),
                dp(14)
            )

            background = GradientDrawable().apply {
                setColor(Color.parseColor(note.color))
                cornerRadius = dp(18).toFloat()
            }

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }

            setOnClickListener {
                showNoteDialog(note)
            }
        }

        // Top Row
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleView = TextView(this).apply {

            text = note.title
            textSize = 17f

            setTextColor(Color.parseColor("#292333"))
            setTypeface(null, Typeface.BOLD)

            maxLines = 2

            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        }

        val pinButton = TextView(this).apply {

            text = if (note.isPinned) "📌" else "Pin"
            textSize = 14f

            setTextColor(Color.parseColor("#51465D"))

            setPadding(
                dp(10),
                dp(6),
                dp(4),
                dp(6)
            )

            setOnClickListener {

                lifecycleScope.launch(Dispatchers.IO) {
                    noteDao.updatePinStatus(
                        noteId = note.id,
                        isPinned = !note.isPinned
                    )
                }
            }
        }

        // Three Dot Menu Button
        val menuButton = TextView(this).apply {

            layoutParams = LinearLayout.LayoutParams(
                dp(40),
                dp(40)
            )

            gravity = Gravity.CENTER
            text = "⋮"
            textSize = 26f

            setTextColor(Color.parseColor("#51465D"))

            isClickable = true
            isFocusable = true

            setOnClickListener {
                showNoteMenu(menuButton = this, note = note)
            }
        }

        topRow.addView(titleView)
        topRow.addView(pinButton)
        topRow.addView(menuButton)

        card.addView(topRow)

        // Note Content
        if (note.content.isNotBlank()) {

            val contentView = TextView(this).apply {

                text = note.content
                textSize = 14f

                setTextColor(Color.parseColor("#594F60"))

                setLineSpacing(dp(3).toFloat(), 1f)

                maxLines = 8

                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(10)
                }
            }

            card.addView(contentView)
        }

        // Bottom Row

        return card
    }


    // Show Note Menu
    private fun showNoteMenu(
        menuButton: View,
        note: NoteEntity
    ) {

        val menu = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(12).toFloat()
            }

            elevation = dp(8).toFloat()
        }

        val editOption = createNoteMenuOption(
            "✎   Edit",
            "#51465D"
        )

        val deleteOption = createNoteMenuOption(
            "🗑   Delete",
            "#B3261E"
        )

        menu.addView(editOption)
        menu.addView(deleteOption)

        val popupWindow = PopupWindow(
            menu,
            dp(150),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        )

        popupWindow.elevation = dp(8).toFloat()
        popupWindow.isOutsideTouchable = true

        editOption.setOnClickListener {
            popupWindow.dismiss()
            showNoteDialog(note)
        }

        deleteOption.setOnClickListener {
            popupWindow.dismiss()
            confirmDelete(note)
        }

        popupWindow.showAsDropDown(
            menuButton,
            0,
            dp(4),
            Gravity.END
        )
    }

    // Create Popup Menu Option
    private fun createNoteMenuOption(
        label: String,
        textColor: String
    ): TextView {

        return TextView(this).apply {

            text = label
            textSize = 14f

            setTextColor(Color.parseColor(textColor))

            gravity = Gravity.CENTER_VERTICAL

            setPadding(
                dp(14),
                dp(12),
                dp(14),
                dp(12)
            )

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            isClickable = true
            isFocusable = true
        }
    }

    // Create / Edit Note Dialog
    private fun showNoteDialog(existingNote: NoteEntity? = null) {

        val dialogContent = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(22),
                dp(12),
                dp(22),
                dp(8)
            )
        }

        // Title Input
        val titleInput = EditText(this).apply {

            hint = "Note title"
            textSize = 16f

            setSingleLine(true)

            setText(existingNote?.title.orEmpty())
        }

        // Content Input
        val contentInput = EditText(this).apply {

            hint = "Write your note..."
            textSize = 15f

            minLines = 4
            gravity = Gravity.TOP

            setText(existingNote?.content.orEmpty())
        }

        dialogContent.addView(
            titleInput,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        dialogContent.addView(
            contentInput,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(120)
            ).apply {
                topMargin = dp(10)
            }
        )

        // Color Heading
        val colorHeading = TextView(this).apply {

            text = "Note Color"
            textSize = 14f

            setTextColor(Color.DKGRAY)
            setTypeface(null, Typeface.BOLD)

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(16)
                bottomMargin = dp(10)
            }
        }

        dialogContent.addView(colorHeading)

        var selectedColor = existingNote?.color ?: noteColors.first()

        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val colorViews = mutableListOf<TextView>()

        fun updateColorSelection() {

            colorViews.forEach { colorView ->

                val color = colorView.tag as String

                colorView.background = GradientDrawable().apply {

                    shape = GradientDrawable.OVAL

                    setColor(Color.parseColor(color))

                    setStroke(
                        dp(if (color == selectedColor) 3 else 1),
                        if (color == selectedColor) {
                            Color.DKGRAY
                        } else {
                            Color.LTGRAY
                        }
                    )
                }
            }
        }

        // Color Options
        noteColors.forEach { color ->

            val colorView = TextView(this).apply {

                tag = color

                layoutParams = LinearLayout.LayoutParams(
                    dp(34),
                    dp(34)
                ).apply {
                    marginEnd = dp(10)
                }

                setOnClickListener {

                    selectedColor = color

                    updateColorSelection()
                }
            }

            colorViews.add(colorView)

            colorRow.addView(colorView)
        }

        dialogContent.addView(colorRow)

        updateColorSelection()

        // Dialog
        val dialog = AlertDialog.Builder(this)
            .setTitle(
                if (existingNote == null) {
                    "Create Note"
                } else {
                    "Edit Note"
                }
            )
            .setView(dialogContent)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create()

        dialog.setOnShowListener {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {

                    val title = titleInput.text.toString().trim()

                    val content = contentInput.text.toString().trim()

                    if (title.isEmpty()) {

                        titleInput.error = "Please enter note title"

                        titleInput.requestFocus()

                        return@setOnClickListener
                    }

                    val currentTime = System.currentTimeMillis()

                    lifecycleScope.launch {

                        withContext(Dispatchers.IO) {

                            if (existingNote == null) {

                                // Insert New Note
                                noteDao.insertNote(
                                    NoteEntity(
                                        title = title,
                                        content = content,
                                        color = selectedColor
                                    )
                                )

                            } else {

                                // Update Existing Note
                                noteDao.updateNote(
                                    existingNote.copy(
                                        title = title,
                                        content = content,
                                        color = selectedColor,
                                        updatedAt = currentTime
                                    )
                                )
                            }
                        }

                        dialog.dismiss()
                    }
                }
        }

        dialog.show()
    }

    // Delete Confirmation
    private fun confirmDelete(note: NoteEntity) {

        AlertDialog.Builder(this)
            .setTitle("Delete Note?")
            .setMessage("Are you sure you want to delete this note?")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ ->

                lifecycleScope.launch(Dispatchers.IO) {
                    noteDao.deleteNote(note)
                }
            }
            .show()
    }

    // DP Converter
    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
