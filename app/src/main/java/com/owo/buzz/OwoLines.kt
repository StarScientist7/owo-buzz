package com.owo.buzz

// What Buzz's OWO says. Short, soft, sleepy; never pushy.
// Facts are well-established ones only: OWO must never teach anyone something false.

import kotlin.random.Random

object OwoLines {
    private fun pick(vararg s: String) = s[Random.nextInt(s.size)]

    private fun name(label: String) = label.trim().let { if (it.length <= 18) it else it.take(16).trimEnd() + "…" }

    /** a new buzz was set */
    fun set(time: String, label: String, inText: String): String {
        if (label.isNotBlank()) return pick("“${name(label)}” at $time. you've got this 💪", "$time for “${name(label)}”. noted ✨")
        return pick("$time it is. sleep well 🌙", "set! a gentle buzz at $time", "$time? I'll be ready ✨", "in $inText. no noise, just a nudge")
    }
    fun removed() = pick("cancelled. extra sleep! 😴", "gone. enjoy the lie-in", "poof! one less buzz")
    fun off() = pick("paused. it'll stay quiet", "taking a night off? 🌙")
    fun on() = pick("back on! 🌙", "on again. I'll nudge you")
    fun none() = pick("no buzzes yet. sleeping in?", "nothing set. tap + New buzz when you need one")
    /** opening the app late in the evening with a buzz set */
    fun night(inText: String) = pick("next buzz in $inText. sleep well 🌙", "$inText till your buzz. rest up", "phone down soon? next buzz in $inText")
    fun morning() = pick("good morning ☀", "morning! did you sleep well?", "rise and shine ☀")

    fun tap() = pick("hi!", "shh… people are sleeping", "OWO at your service!", "need a buzz? tap + New buzz", "o w o")
    fun wake() = pick("I was NOT asleep 👀", "huh? I'm up, I'm up!", "five more minutes…")
    fun drop() = pick("wheee!", "whoa, careful!", "I'm awake now!", "again! again!")

    fun fact() = "did you know? " + FACTS[Random.nextInt(FACTS.size)]
    private val FACTS = listOf(
        "we spend about a third of our lives asleep.",
        "one sleep cycle lasts roughly 90 minutes.",
        "most vivid dreams happen during REM sleep.",
        "your body temperature drops a little as you fall asleep.",
        "bright screens late at night can make it harder to fall asleep.",
        "dolphins sleep with half of their brain at a time.",
        "sea otters hold hands while they sleep so they don't drift apart.",
        "koalas can sleep up to 20 hours a day.",
        "wild elephants may sleep only about 2 hours a night.",
        "bats sleep hanging upside down.",
        "astronauts strap themselves in to sleep so they don't float around.",
        "“alarm” comes from the Italian “all'arme!”, meaning “to arms!”.",
        "a short nap of 10 to 20 minutes can refresh you without the grogginess.",
        "teenagers need about 8 to 10 hours of sleep a night.",
        "the Moon drifts about 3.8 cm further from Earth every year.",
        "the light from some stars you see left them thousands of years ago.",
        "a gentle vibration can wake you up without waking the room.",
        "giraffes usually sleep less than 5 hours a day.",
        "going to bed at the same time each night helps you sleep better.",
        "your brain stays busy while you sleep, sorting the day's memories.",
    )
}
