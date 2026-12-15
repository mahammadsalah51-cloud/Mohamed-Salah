package com.example.callguard

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tv = TextView(this)
        tv.text = "حامي المكالمات شغال"
        tv.textSize = 24f
        setContentView(tv)
    }
}
