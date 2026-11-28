package com.curlyahn.dotverse.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.curlyahn.dotverse.DotVerseApp

const val DUE_DECK_ID = "__due"

@Composable
fun DotVerseNavHost(app: DotVerseApp) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                app = app,
                openDeck = { nav.navigate("deck/$it") },
                addCard = { nav.navigate("add?deckId=") },
                openHelp = { nav.navigate("help") }
            )
        }
        composable("help") { HelpScreen(back = { nav.popBackStack() }) }
        composable("deck/{deckId}", arguments = listOf(navArgument("deckId") { type = NavType.StringType })) {
            val deckId = it.arguments?.getString("deckId").orEmpty()
            DeckScreen(
                app = app, deckId = deckId,
                back = { nav.popBackStack() },
                practice = { cardId -> nav.navigate("practice/$cardId") },
                addCard = { nav.navigate("add?deckId=$deckId") }
            )
        }
        composable("add?deckId={deckId}", arguments = listOf(navArgument("deckId") { type = NavType.StringType; defaultValue = "" })) {
            AddCardScreen(
                app = app,
                initialDeckId = it.arguments?.getString("deckId").orEmpty(),
                back = { nav.popBackStack() },
                added = { cardId -> nav.popBackStack(); nav.navigate("practice/$cardId") }
            )
        }
        composable("practice/{cardId}", arguments = listOf(navArgument("cardId") { type = NavType.LongType })) {
            PracticeScreen(app = app, cardId = it.arguments?.getLong("cardId") ?: 0L, back = { nav.popBackStack() })
        }
    }
}
