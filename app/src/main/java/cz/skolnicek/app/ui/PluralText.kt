package cz.skolnicek.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import cz.skolnicek.app.util.Plurals
import cz.skolnicek.app.util.Texts

/** Jednotky v množném čísle pro Compose obrazovky. */
@Composable
fun pluralLessons(count: Int): String = Plurals.lessons(LocalContext.current, count)

@Composable
fun pluralSubjects(count: Int): String = Plurals.subjects(LocalContext.current, count)

@Composable
fun pluralGrades(count: Int): String = Plurals.grades(LocalContext.current, count)

@Composable
fun pluralExams(count: Int): String = Plurals.exams(LocalContext.current, count)

@Composable
fun pluralHomework(count: Int): String = Plurals.homework(LocalContext.current, count)

@Composable
fun pluralActivities(count: Int): String = Plurals.activities(LocalContext.current, count)

@Composable
fun slotLabelText(slot: Int): String = Texts.slotLabel(LocalContext.current, slot)

@Composable
fun timeAgoText(timestamp: Long): String = Texts.timeAgo(LocalContext.current, timestamp)
