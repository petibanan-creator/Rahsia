package com.xauusd.signalpro

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    @Volatile private var loading = false
    private var autoRefresh = false

    private val refreshTask = object : Runnable {
        override fun run() {
            if (autoRefresh) {
                fetchSnapshot()
                handler.postDelayed(this, 2000)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(refreshTask)
    }

    override fun onPause() {
        handler.removeCallbacks(refreshTask)
        super.onPause()
    }

    private val bg = Color.rgb(13, 22, 32)
    private val panel = Color.rgb(27, 42, 56)
    private lateinit var price: TextView
    private lateinit var status: TextView
    private lateinit var zones: TextView
    private lateinit var signal: TextView
    private lateinit var endpoint: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(22, 28, 22, 20)
            setBackgroundColor(bg)
        }
        fun text(value:String, size:Float, color:Int=Color.WHITE, bold:Boolean=false):TextView =
            TextView(this).apply { text=value; textSize=size; setTextColor(color); if(bold) setTypeface(null,1); setPadding(0,8,0,8) }
        root.addView(text("XAUUSD SIGNAL PRO",24f,Color.WHITE,true))
        root.addView(text("MT5 BROKER • M5 / M15 / H1",12f,Color.LTGRAY))
        price=text("XAUUSD: Menunggu data MT5",22f,Color.WHITE,true); root.addView(price)
        status=text("STATUS: DISCONNECTED",16f,Color.YELLOW,true); root.addView(status)
        val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(16,12,16,12); setBackgroundColor(panel) }
        card.addView(text("STANDBY ZONE",18f,Color.WHITE,true))
        zones=text("BUY: menunggu data\nSELL: menunggu data\nMaksimum 3 zone setiap arah",14f)
        card.addView(zones); root.addView(card)
        root.addView(text("SIGNAL / PENGESAHAN",16f,Color.WHITE,true))
        signal=text("WAITING — tunggu harga masuk zone dan pengesahan candle.",14f,Color.LTGRAY)
        root.addView(signal)
        root.addView(text("Sambungan Firebase",12f,Color.LTGRAY))
        endpoint=EditText(this).apply { setSingleLine(true); setText("http://YOUR-VPS-IP:5000/snapshot"); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY) }
        endpoint.visibility = android.view.View.GONE
        root.addView(endpoint)
        val btn=Button(this).apply { text="SAMBUNG / REFRESH"; setOnClickListener {
        autoRefresh = true
        handler.removeCallbacks(refreshTask)
        handler.post(refreshTask)
    } }
        root.addView(btn)
        root.addView(text("Versi prototaip: data live memerlukan MT5 EA + bridge VPS. Tiada trade automatik.",11f,Color.LTGRAY))
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun fetchSnapshot() {
        if (loading) return
        loading = true
        val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        if (user == null) {
            loading = false
            showFirebaseLogin()
            return
        }
        status.text = "STATUS: CONNECTING..."
        com.google.firebase.database.FirebaseDatabase.getInstance(
            "https://xauusd-signal-pro-dc7ce-default-rtdb.asia-southeast1.firebasedatabase.app/"
        ).getReference("snapshot").get().addOnSuccessListener { snapshot ->
            loading = false
            val body = org.json.JSONObject.wrap(snapshot.value)?.toString() ?: "null"
            if (!snapshot.exists()) {
                status.text = "STATUS: MENUNGGU DATA MT5"
                return@addOnSuccessListener
            }
            try {
                val j=JSONObject(body)
val age = try {
    System.currentTimeMillis() -
    java.time.Instant.parse(j.optString("updated")).toEpochMilli()
} catch (e: Exception) {
    Long.MAX_VALUE
}

if (age > 10000L || age < 0L) {
    runOnUiThread {
        status.text = "STATUS: DATA LAPUK"
        price.text = "XAUUSD: Menunggu data live"
        zones.text = "Menunggu zone terkini"
        signal.text = "WAITING - Data tidak terkini"
        signal.setTextColor(Color.YELLOW)
    }
    return@addOnSuccessListener
}

                runOnUiThread {
                    price.text="XAUUSD: "+j.optString("bid","—")+" / "+j.optString("ask","—")
                    status.text="STATUS: CONNECTED • "+j.optString("symbol","XAUUSD")
                    val z = j.optJSONObject("zones")
val t = j.optJSONObject("trends")

zones.text = buildString {
    append("TREND\n")
    for (tf in listOf("M5", "M15", "H1")) {
        append("$tf: ${t?.optString(tf) ?: "-"}\n")
    }
    for (side in listOf("BUY", "SELL")) {
        append("\n$side STANDBY\n")
        val arr = z?.optJSONArray(side)
        if (arr == null || arr.length() == 0) {
            append("Menunggu zone\n")
        } else {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                append("${i+1}. ${item.optString("low")} - ${item.optString("high")}\n")
            }
        }
    }
}

val direction = j.optString("signal", "WAITING")
signal.text = buildString {
    append("SIGNAL: $direction\n")
    append(j.optString("reason", "Menunggu data"))
    if (direction == "BUY" || direction == "SELL") {
        append("\nENTRY: ${j.optString("entry", "-")}")
        append("\nSL: ${j.optString("sl", "-")}")
        append("\nTP: ${j.optString("tp", "-")}")
        append("\nRR: ${j.optString("rr", "-")}")
    }
}
signal.setTextColor(when(direction) {
    "BUY" -> Color.GREEN
    "SELL" -> Color.RED
    else -> Color.YELLOW
})
                }

            } catch (e:Exception) {
                runOnUiThread { status.text="STATUS: GAGAL SAMBUNG"; signal.text="Semak data Firebase." }
            }
        loading = false
        }.addOnFailureListener {
            loading = false
            status.text = "STATUS: GAGAL SAMBUNG FIREBASE"
}
    }

    private fun showFirebaseLogin() {
        autoRefresh = false
        val email = EditText(this).apply {
            hint = "Email"
            inputType = 33
        }
        val password = EditText(this).apply {
            hint = "Password"
            inputType = 129
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32,16,32,16)
            addView(email)
            addView(password)
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Login XAUUSD SIGNAL PRO")
            .setView(form)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Login") { _, _ ->
                com.google.firebase.auth.FirebaseAuth.getInstance()
                    .signInWithEmailAndPassword(
                        email.text.toString().trim(),
                        password.text.toString()
                    ).addOnSuccessListener {
                        autoRefresh = true
                        handler.removeCallbacks(refreshTask)
                        handler.post(refreshTask)
                    }.addOnFailureListener {
                        status.text = "LOGIN GAGAL"
                        Toast.makeText(this, "Semak email dan password", Toast.LENGTH_LONG).show()
                    }
            }.show()
    }
}
