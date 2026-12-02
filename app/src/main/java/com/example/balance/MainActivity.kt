package com.example.balance

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private val ussdCode = "*222#"   // change this if needed
    private lateinit var header: TextView
    private lateinit var sub: TextView
    private lateinit var raw: TextView
    private lateinit var btn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = resources.displayMetrics.density

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        // Top row header (balance)
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1B5E20"))
            setPadding((16 * dp).toInt(), (36 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt())
        }
        header = TextView(this).apply {
            textSize = 28f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        sub = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.parseColor("#C8E6C9"))
        }
        top.addView(header)
        top.addView(sub)
        root.addView(top, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        btn = Button(this).apply {
            text = "Check"
            setOnClickListener { checkBalance() }
        }
        val lp = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            setMargins((16 * dp).toInt(), (24 * dp).toInt(), (16 * dp).toInt(), (8 * dp).toInt())
        }
        root.addView(btn, lp)

        raw = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.START
            setPadding((16 * dp).toInt(), (8 * dp).toInt(), (16 * dp).toInt(), 0)
        }
        root.addView(raw)

        setContentView(root)

        // Show last saved result
        val p = getSharedPreferences("bal", MODE_PRIVATE)
        header.text = p.getString("balance", "Balance: --")
        sub.text = p.getString("sub", "Tap Check")
        raw.text = p.getString("raw", "")
    }

    private fun checkBalance() {
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), 1)
            return
        }
        val tm = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        btn.isEnabled = false
        sub.text = "Checking..."
        try {
            tm.sendUssdRequest(ussdCode, object : TelephonyManager.UssdResponseCallback() {
                override fun onReceiveUssdResponse(
                    telephonyManager: TelephonyManager, request: String, response: CharSequence
                ) {
                    btn.isEnabled = true
                    showResult(response.toString())
                }

                override fun onReceiveUssdResponseFailed(
                    telephonyManager: TelephonyManager, request: String, failureCode: Int
                ) {
                    btn.isEnabled = true
                    sub.text = "Failed (code $failureCode). Try again."
                }
            }, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            btn.isEnabled = true
            sub.text = "Error: ${e.message}"
        }
    }

    private fun showResult(text: String) {
        // Example: "Bal:TK 0.07 Val:22/01/2027;To get emergency..."
        val bal = Regex("Bal:\\s*([A-Za-z]+)\\s*([0-9.,]+)", RegexOption.IGNORE_CASE).find(text)
        val val_ = Regex("Val:\\s*([0-9/\\-]+)", RegexOption.IGNORE_CASE).find(text)

        val headerText = if (bal != null) "Balance: ${bal.groupValues[1].uppercase()} ${bal.groupValues[2]}"
                         else "Balance: not found"
        val subText = if (val_ != null) "Valid till ${val_.groupValues[1]}" else ""

        header.text = headerText
        sub.text = subText
        raw.text = text

        getSharedPreferences("bal", MODE_PRIVATE).edit()
            .putString("balance", headerText).putString("sub", subText).putString("raw", text)
            .apply()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        if (res.isNotEmpty() && res[0] == PackageManager.PERMISSION_GRANTED) checkBalance()
        else sub.text = "Phone permission is needed"
    }
}
