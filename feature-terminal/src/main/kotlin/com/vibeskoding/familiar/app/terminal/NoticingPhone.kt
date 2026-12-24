package com.vibeskoding.familiar.app.terminal

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes
import com.vibeskoding.familiar.app.adapter.terminal.AndroidPhone
import com.vibeskoding.familiar.app.presentation.terminal.PhoneActions

/** The phone, with a short message when it cannot do what the person asked for. [context] is the application's. */
internal class NoticingPhone(private val context: Context) : PhoneActions {
    private val phone = AndroidPhone(context)

    override fun clipboardText(): String? = phone.clipboardText()

    override fun copy(text: String) = check(phone.copy(text), R.string.terminal_copy_failed)

    override fun openLink(address: String) = check(phone.open(address), R.string.terminal_link_failed)

    private fun check(worked: Boolean, @StringRes problem: Int) {
        if (!worked) Toast.makeText(context, problem, Toast.LENGTH_LONG).show()
    }
}
