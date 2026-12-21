package com.bipin.cybercalc

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

import android.widget.Toast
import org.json.JSONArray
import java.text.DecimalFormat
import java.util.Locale

class MainActivity : Activity() {

    private val PREF_NAME = "CyberCalcPrefs"
    private val KEY_HISTORY = "calc_history"
    private lateinit var prefs: SharedPreferences

    // Colors
    private val COLOR_AMOLED = Color.parseColor("#000000")
    private val COLOR_CARD = Color.parseColor("#121212")
    private val COLOR_CYAN = Color.parseColor("#00E5FF")
    private val COLOR_TEXT_WHITE = Color.parseColor("#FFFFFF")
    private val COLOR_TEXT_MUTED = Color.parseColor("#808080")
    private val COLOR_BTN_DARK = Color.parseColor("#1C1C1E")
    private val COLOR_BTN_OPERATOR = Color.parseColor("#2C2C2E")

    // State
    private var currentTab = 0 // 0 = Calculator, 1 = Converter
    private val historyList = ArrayList<String>()

    // Calculator Views
    private lateinit var inputExpression: EditText
    private lateinit var textLiveResult: TextView
    private lateinit var historyContainer: LinearLayout

    // Converter Views
    private lateinit var convInput: EditText
    private lateinit var convOutput: TextView
    private lateinit var btnKmToMile: Button
    private lateinit var btnMileToKm: Button
    private lateinit var btnKgToLb: Button
    private lateinit var btnLbToKg: Button
    private lateinit var btnCtoF: Button
    private lateinit var btnFtoC: Button
    private lateinit var btnMbToGb: Button
    private lateinit var btnGbToMb: Button
    private var currentConverterMode = 0 // 0: KM->Mile, 1: Mile->KM, 2: KG->Lb, 3: Lb->KG, 4: C->F, 5: F->C, 6: MB->GB, 7: GB->MB

    private val decimalFormat = DecimalFormat("#.##########")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        loadHistory()

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_AMOLED)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Top Bar / Title & Tabs
        val topBar = createTopBar()
        rootLayout.addView(topBar)

        // 2. Main Content Container (Switchable via Tab)
        val contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        
        val calcView = buildCalculatorView()
        val convView = buildConverterView()

        contentContainer.addView(calcView)
        contentContainer.addView(convView)
        rootLayout.addView(contentContainer)

        // Initial tab display
        updateTabVisibility(calcView, convView)

        // 3. Footer
        val footer = TextView(this).apply {
            text = "Crafted by Bipin Kumar"
            setTextColor(COLOR_TEXT_MUTED)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 24)
        }
        rootLayout.addView(footer)

        setContentView(rootLayout)
    }

    private fun createTopBar(): View {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(32, 32, 32, 16)
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "CYBERCALC"
            setTextColor(COLOR_CYAN)
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        layout.addView(title)

        val tabCalc = Button(this).apply {
            text = "CALC"
            textSize = 12f
            setTextColor(COLOR_AMOLED)
            setBackgroundColor(COLOR_CYAN)
            setPadding(24, 12, 24, 12)
            setOnClickListener {
                currentTab = 0
                updateTabVisibility(null, null)
                this.setBackgroundColor(COLOR_CYAN)
                this.setTextColor(COLOR_AMOLED)
            }
        }

        val tabConv = Button(this).apply {
            text = "CONVERT"
            textSize = 12f
            setTextColor(COLOR_CYAN)
            background = createRoundedDrawable(COLOR_CARD, 16f)
            setPadding(24, 12, 24, 12)
            setOnClickListener {
                currentTab = 1
                updateTabVisibility(null, null)
                this.setBackgroundColor(COLOR_CYAN)
                this.setTextColor(COLOR_AMOLED)
            }
        }

        layout.addView(tabCalc)
        
        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(16, 1)
        }
        layout.addView(spacer)
        layout.addView(tabConv)

        return layout
    }

    private lateinit var calcRootView: View
    private lateinit var convRootView: View

    private fun updateTabVisibility(calc: View?, conv: View?) {
        val cView = if (::calcRootView.isInitialized) calcRootView else calc
        val cvView = if (::convRootView.isInitialized) convRootView else conv

        if (cView != null && cvView != null) {
            if (currentTab == 0) {
                cView.visibility = View.VISIBLE
                cvView.visibility = View.GONE
            } else {
                cView.visibility = View.GONE
                cvView.visibility = View.VISIBLE
            }
        }
    }

    // =========================================================================
    // CALCULATOR VIEW
    // =========================================================================
    private fun buildCalculatorView(): View {
        val mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }
        calcRootView = mainLayout

        // Display Card (Input & Live Result)
        val displayCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createRoundedDrawable(COLOR_CARD, 24f)
            setPadding(32, 32, 32, 32)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(24, 8, 24, 16)
            layoutParams = params
        }

        inputExpression = EditText(this).apply {
            hint = "0"
            setHintTextColor(COLOR_TEXT_MUTED)
            setTextColor(COLOR_TEXT_WHITE)
            textSize = 32f
            background = null
            isSingleLine = true
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    calculateLiveResult(s.toString())
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        displayCard.addView(inputExpression)

        textLiveResult = TextView(this).apply {
            text = ""
            setTextColor(COLOR_CYAN)
            textSize = 20f
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        displayCard.addView(textLiveResult)

        mainLayout.addView(displayCard)

        // Keypad Grid
        val keypadLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            params.setMargins(16, 0, 16, 16)
            layoutParams = params
        }

        // Rows of buttons
        val rows = arrayOf(
            arrayOf("C", "⌫", "(", ")"),
            arrayOf("sin", "cos", "tan", "÷"),
            arrayOf("7", "8", "9", "×"),
            arrayOf("4", "5", "6", "-"),
            arrayOf("1", "2", "3", "+"),
            arrayOf("0", ".", "^", "=")
        )

        for (row in rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }
            for (btnText in row) {
                val btn = Button(this).apply {
                    text = btnText
                    textSize = 18f
                    setTextColor(COLOR_TEXT_WHITE)
                    background = createRoundedDrawable(COLOR_BTN_DARK, 16f)
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        1f
                    ).apply {
                        setMargins(8, 8, 8, 8)
                    }

                    // Styling specific buttons
                    when (btnText) {
                        "C", "⌫" -> setTextColor(COLOR_CYAN)
                        "÷", "×", "-", "+", "^", "=" -> {
                            setBackgroundColor(COLOR_BTN_OPERATOR)
                            background = createRoundedDrawable(COLOR_BTN_OPERATOR, 16f)
                            if (btnText == "=") {
                                setTextColor(COLOR_CYAN)
                            }
                        }
                    }

                    setOnClickListener {
                        onCalculatorButtonClicked(btnText)
                    }
                }
                rowLayout.addView(btn)
            }
            keypadLayout.addView(rowLayout)
        }

        mainLayout.addView(keypadLayout)

        // History Section Toggle / Container
        val historyToggleLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createRoundedDrawable(COLOR_CARD, 24f)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                200
            )
            params.setMargins(24, 0, 24, 24)
            layoutParams = params
        }

        val historyHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(24, 16, 24, 8)
        }

        val historyTitle = TextView(this).apply {
            text = "HISTORY"
            setTextColor(COLOR_CYAN)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        historyHeader.addView(historyTitle)

        val clearHistoryBtn = TextView(this).apply {
            text = "CLEAR"
            setTextColor(COLOR_TEXT_MUTED)
            textSize = 12f
            setOnClickListener {
                historyList.clear()
                saveHistory()
                refreshHistoryUI()
                Toast.makeText(this@MainActivity, "History cleared", Toast.LENGTH_SHORT).show()
            }
        }
        historyHeader.addView(clearHistoryBtn)
        historyToggleLayout.addView(historyHeader)

        val historyScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }

        historyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 0, 24, 16)
        }
        historyScroll.addView(historyContainer)
        historyToggleLayout.addView(historyScroll)

        mainLayout.addView(historyToggleLayout)
        refreshHistoryUI()

        return mainLayout
    }

    private fun onCalculatorButtonClicked(value: String) {
        val currentText = inputExpression.text.toString()
        val cursorPosition = inputExpression.selectionStart

        when (value) {
            "C" -> {
                inputExpression.setText("")
                textLiveResult.text = ""
            }
            "⌫" -> {
                if (currentText.isNotEmpty() && cursorPosition > 0) {
                    val sb = StringBuilder(currentText)
                    sb.deleteCharAt(cursorPosition - 1)
                    inputExpression.setText(sb.toString())
                    inputExpression.setSelection(cursorPosition - 1)
                }
            }
            "=" -> {
                if (currentText.isNotEmpty()) {
                    val res = evaluateExpression(currentText)
                    if (res != "Error") {
                        val historyItem = "$currentText = $res"
                        historyList.add(0, historyItem)
                        if (historyList.size > 20) historyList.removeAt(historyList.size - 1)
                        saveHistory()
                        refreshHistoryUI()

                        inputExpression.setText(res)
                        inputExpression.setSelection(res.length)
                        textLiveResult.text = ""
                    }
                }
            }
            "sin", "cos", "tan" -> {
                insertAtCursor("$value(")
            }
            else -> {
                insertAtCursor(value)
            }
        }
    }

    private fun insertAtCursor(str: String) {
        val currentText = inputExpression.text.toString()
        val start = Math.max(inputExpression.selectionStart, 0)
        val end = Math.max(inputExpression.selectionEnd, 0)
        val sb = StringBuilder(currentText)
        sb.replace(Math.min(start, end), Math.max(start, end), str)
        inputExpression.setText(sb.toString())
        inputExpression.setSelection(Math.min(start, end) + str.length)
    }

    private fun calculateLiveResult(expr: String) {
        if (expr.isEmpty()) {
            textLiveResult.text = ""
            return
        }
        val result = evaluateExpression(expr)
        if (result != "Error") {
            textLiveResult.text = "= $result"
        } else {
            textLiveResult.text = ""
        }
    }

    // =========================================================================
    // PARSER & EVALUATOR ENGINE (Zero External Dependencies)
    // =========================================================================
    private fun evaluateExpression(str: String): String {
        try {
            // Preprocess operators
            val sanitized = str.replace("×", "*")
                .replace("÷", "/")
                .replace("^", "^")

            val tokens = tokenize(sanitized)
            val postfix = infixToPostfix(tokens)
            val result = evaluatePostfix(postfix)

            if (result.isNaN() || result.isInfinite()) return "Error"
            return decimalFormat.format(result)
        } catch (e: Exception) {
            return "Error"
        }
    }

    private fun tokenize(s: String): List<String> {
        val tokens = ArrayList<String>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c.isWhitespace()) {
                i++
                continue
            }
            if (c.isDigit() || c == '.') {
                val sb = StringBuilder()
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) {
                    sb.append(s[i])
                    i++
                }
                tokens.add(sb.toString())
                continue
            }
            // Check for functions like sin, cos, tan
            if (c.isLetter()) {
                val sb = StringBuilder()
                while (i < s.length && s[i].isLetter()) {
                    sb.append(s[i])
                    i++
                }
                tokens.add(sb.toString())
                continue
            }
            // Operators and brackets
            tokens.add(c.toString())
            i++
        }
        return tokens
    }

    private fun getPrecedence(op: String): Int {
        return when (op) {
            "+", "-" -> 1
            "*", "/" -> 2
            "^" -> 3
            "sin", "cos", "tan" -> 4
            else -> 0
        }
    }

    private fun infixToPostfix(tokens: List<String>): List<String> {
        val output = ArrayList<String>()
        val stack = ArrayList<String>()

        for (token in tokens) {
            if (token.toDoubleOrNull() != null) {
                output.add(token)
            } else if (token == "sin" || token == "cos" || token == "tan") {
                stack.add(token)
            } else if (token == "(") {
                stack.add(token)
            } else if (token == ")") {
                while (stack.isNotEmpty() && stack.last() != "(") {
                    output.add(stack.removeAt(stack.size - 1))
                }
                if (stack.isNotEmpty() && stack.last() == "(") {
                    stack.removeAt(stack.size - 1)
                }
                if (stack.isNotEmpty() && (stack.last() == "sin" || stack.last() == "cos" || stack.last() == "tan")) {
                    output.add(stack.removeAt(stack.size - 1))
                }
            } else {
                // Operator
                while (stack.isNotEmpty() && getPrecedence(stack.last()) >= getPrecedence(token)) {
                    output.add(stack.removeAt(stack.size - 1))
                }
                stack.add(token)
            }
        }
        while (stack.isNotEmpty()) {
            output.add(stack.removeAt(stack.size - 1))
        }
        return output
    }

    private fun evaluatePostfix(postfix: List<String>): Double {
        val stack = ArrayList<Double>()
        for (token in postfix) {
            val d = token.toDoubleOrNull()
            if (d != null) {
                stack.add(d)
            } else if (token == "sin" || token == "cos" || token == "tan") {
                if (stack.isEmpty()) throw IllegalArgumentException()
                val a = stack.removeAt(stack.size - 1)
                val rad = Math.toRadians(a)
                val res = when (token) {
                    "sin" -> Math.sin(rad)
                    "cos" -> Math.cos(rad)
                    "tan" -> Math.tan(rad)
                    else -> 0.0
                }
                stack.add(res)
            } else {
                if (stack.size < 2) throw IllegalArgumentException()
                val b = stack.removeAt(stack.size - 1)
                val a = stack.removeAt(stack.size - 1)
                val res = when (token) {
                    "+" -> a + b
                    "-" -> a - b
                    "*" -> a * b
                    "/" -> {
                        if (b == 0.0) throw ArithmeticException()
                        a / b
                    }
                    "^" -> Math.pow(a, b)
                    else -> 0.0
                }
                stack.add(res)
            }
        }
        if (stack.size != 1) throw IllegalArgumentException()
        return stack[0]
    }

    private fun refreshHistoryUI() {
        historyContainer.removeAllViews()
        for (item in historyList) {
            val itemLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 12, 0, 12)
                gravity = Gravity.CENTER_VERTICAL
            }

            val tv = TextView(this).apply {
                text = item
                setTextColor(COLOR_TEXT_WHITE)
                textSize = 16f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            itemLayout.addView(tv)

            val copyBtn = TextView(this).apply {
                text = "COPY"
                setTextColor(COLOR_CYAN)
                textSize = 12f
                setOnClickListener {
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = ClipData.newPlainText("CyberCalc", item.split("=").last().trim())
                    clipboard.setPrimaryClip(clip)
                    Toast.makeText(this@MainActivity, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                }
            }
            itemLayout.addView(copyBtn)

            historyContainer.addView(itemLayout)
        }
    }

    private fun saveHistory() {
        val jsonArray = JSONArray()
        for (item in historyList) {
            jsonArray.put(item)
        }
        prefs.edit().putString(KEY_HISTORY, jsonArray.toString()).apply()
    }

    private fun loadHistory() {
        val jsonStr = prefs.getString(KEY_HISTORY, null) ?: return
        try {
            val jsonArray = JSONArray(jsonStr)
            historyList.clear()
            for (i in 0 until jsonArray.length()) {
                historyList.add(jsonArray.getString(i))
            }
        } catch (e: Exception) {
            // Fallback
        }
    }

    // =========================================================================
    // UNIT CONVERTER VIEW
    // =========================================================================
    private fun buildConverterView(): View {
        val mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }
        convRootView = mainLayout

        // Category Selection Row 1
        val catRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(24, 16, 24, 8)
        }
        btnKmToMile = createConvButton("KM ➔ Mile", 0)
        btnMileToKm = createConvButton("Mile ➔ KM", 1)
        btnKgToLb = createConvButton("KG ➔ Lb", 2)
        btnLbToKg = createConvButton("Lb ➔ KG", 3)

        catRow1.addView(btnKmToMile)
        catRow1.addView(btnMileToKm)
        catRow1.addView(btnKgToLb)
        catRow1.addView(btnLbToKg)
        mainLayout.addView(catRow1)

        // Category Selection Row 2
        val catRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(24, 0, 24, 16)
        }
        btnCtoF = createConvButton("°C ➔ °F", 4)
        btnFtoC = createConvButton("°F ➔ °C", 5)
        btnMbToGb = createConvButton("MB ➔ GB", 6)
        btnGbToMb = createConvButton("GB ➔ MB", 7)

        catRow2.addView(btnCtoF)
        catRow2.addView(btnFtoC)
        catRow2.addView(btnMbToGb)
        catRow2.addView(btnGbToMb)
        mainLayout.addView(catRow2)

        // Converter Input/Output Card
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createRoundedDrawable(COLOR_CARD, 24f)
            setPadding(32, 32, 32, 32)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(24, 16, 24, 24)
            layoutParams = params
        }

        val lblInput = TextView(this).apply {
            text = "ENTER VALUE"
            setTextColor(COLOR_TEXT_MUTED)
            textSize = 12f
        }
        card.addView(lblInput)

        convInput = EditText(this).apply {
            hint = "0"
            setHintTextColor(COLOR_TEXT_MUTED)
            setTextColor(COLOR_TEXT_WHITE)
            textSize = 32f
            background = null
            isSingleLine = true
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    performConversion()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        card.addView(convInput)

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 32)
        }
        card.addView(spacer)

        val lblOutputTitle = TextView(this).apply {
            text = "RESULT"
            setTextColor(COLOR_TEXT_MUTED)
            textSize = 12f
        }
        card.addView(lblOutputTitle)

        convOutput = TextView(this).apply {
            text = "0"
            setTextColor(COLOR_CYAN)
            textSize = 32f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        card.addView(convOutput)

        mainLayout.addView(card)

        updateConverterSelectionUI()
        return mainLayout
    }

    private fun createConvButton(title: String, mode: Int): Button {
        return Button(this).apply {
            text = title
            textSize = 11f
            setTextColor(COLOR_TEXT_WHITE)
            background = createRoundedDrawable(COLOR_CARD, 12f)
            layoutParams = LinearLayout.LayoutParams(
                0,
                100,
                1f
            ).apply {
                setMargins(4, 4, 4, 4)
            }
            setOnClickListener {
                currentConverterMode = mode
                updateConverterSelectionUI()
                performConversion()
            }
        }
    }

    private fun updateConverterSelectionUI() {
        val buttons = arrayOf(btnKmToMile, btnMileToKm, btnKgToLb, btnLbToKg, btnCtoF, btnFtoC, btnMbToGb, btnGbToMb)
        for (i in buttons.indices) {
            if (i == currentConverterMode) {
                buttons[i].setBackgroundColor(COLOR_CYAN)
                buttons[i].setTextColor(COLOR_AMOLED)
            } else {
                buttons[i].background = createRoundedDrawable(COLOR_CARD, 12f)
                buttons[i].setTextColor(COLOR_TEXT_WHITE)
            }
        }
    }

    private fun performConversion() {
        val text = convInput.text.toString()
        val value = text.toDoubleOrNull()
        if (value == null) {
            convOutput.text = "0"
            return
        }

        val result = when (currentConverterMode) {
            0 -> value * 0.621371 // KM to Miles
            1 -> value / 0.621371 // Miles to KM
            2 -> value * 2.20462  // KG to Pounds
            3 -> value / 2.20462  // Pounds to KG
            4 -> (value * 9.0 / 5.0) + 32.0 // C to F
            5 -> (value - 32.0) * 5.0 / 9.0 // F to C
            6 -> value / 1024.0   // MB to GB
            7 -> value * 1024.0   // GB to MB
            else -> 0.0
        }

        convOutput.text = decimalFormat.format(result)
    }

    // =========================================================================
    // UTILS
    // =========================================================================
    private fun createRoundedDrawable(color: Int, radiusDp: Float): GradientDrawable {
        val radius = radiusDp * resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = radius
        }
    }
}