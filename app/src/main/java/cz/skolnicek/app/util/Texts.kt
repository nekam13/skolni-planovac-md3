package cz.skolnicek.app.util

import android.content.Context
import cz.skolnicek.app.R

/** Krátké texty, které dřív bývaly napevno v kódu. */
object Texts {

    fun slotLabel(context: Context, slot: Int): String = when (slot) {
        0 -> AppLocale.context(context).getString(R.string.h0_nulta_hodina)
        else -> "H$slot"
    }

    fun timeAgo(context: Context, timestamp: Long, now: Long = System.currentTimeMillis()): String {
        val strings = AppLocale.context(context)
        if (timestamp <= 0L) return strings.getString(R.string.zatim_nikdy)
        val diff = (now - timestamp) / 1000
        return when {
            diff < 60 -> strings.getString(R.string.prave_ted)
            diff < 3600 -> strings.getString(R.string.pred_minutami, diff / 60)
            diff < 86_400 -> strings.getString(R.string.pred_hodinami, diff / 3600)
            else -> {
                val days = diff / 86_400
                if (days == 1L) strings.getString(R.string.pred_dnem)
                else strings.getString(R.string.pred_dny, days)
            }
        }
    }
}
