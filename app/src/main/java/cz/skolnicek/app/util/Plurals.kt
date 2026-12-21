package cz.skolnicek.app.util

import android.content.Context
import cz.skolnicek.app.R

/**
 * Jednotky v množném čísle. Tvary jsou v `plurals`, takže čeština i angličtina
 * skloňují správně a v UI nezůstávají napevno zapsané české věty.
 */
object Plurals {

    fun lessons(context: Context, count: Int): String = quantity(context, R.plurals.unit_lessons, count)
    fun subjects(context: Context, count: Int): String = quantity(context, R.plurals.unit_subjects, count)
    fun grades(context: Context, count: Int): String = quantity(context, R.plurals.unit_grades, count)
    fun exams(context: Context, count: Int): String = quantity(context, R.plurals.unit_exams, count)
    fun homework(context: Context, count: Int): String = quantity(context, R.plurals.unit_homework, count)
    fun days(context: Context, count: Int): String = quantity(context, R.plurals.unit_days, count)
    fun activities(context: Context, count: Int): String = quantity(context, R.plurals.unit_activities, count)
    fun records(context: Context, count: Int): String = quantity(context, R.plurals.unit_records, count)

    fun quantity(context: Context, id: Int, count: Int): String =
        AppLocale.context(context).resources.getQuantityString(id, count, count)
}
