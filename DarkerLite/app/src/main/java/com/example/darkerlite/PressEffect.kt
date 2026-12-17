package com.example.darkerlite

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip

object PressEffect {
    @SuppressLint("ClickableViewAccessibility")
    fun attach(v: View, scale: Float = 0.95f) {
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN ->
                    view.animate().scaleX(scale).scaleY(scale)
                        .setDuration(110).setInterpolator(DecelerateInterpolator()).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().scaleX(1f).scaleY(1f)
                        .setDuration(300).setInterpolator(OvershootInterpolator(2.4f)).start()
            }
            false
        }
    }

    fun attachAll(root: View) {
        val clickableCard = root is MaterialCardView && root.isClickable
        if (root is MaterialButton || root is Chip || clickableCard) attach(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) attachAll(root.getChildAt(i))
        }
    }
}
