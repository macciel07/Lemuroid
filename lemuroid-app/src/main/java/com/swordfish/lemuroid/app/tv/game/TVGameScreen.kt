package com.swordfish.lemuroid.app.tv.game

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.swordfish.lemuroid.app.shared.game.BaseGameScreenViewModel
import com.swordfish.lemuroid.app.shared.game.GameSurface
import com.swordfish.libretrodroid.session.SessionState

@Composable
fun TVGameScreen(viewModel: BaseGameScreenViewModel) {
    // No greeting here, the game can begin right away.
    LaunchedEffect(Unit) { viewModel.onBooted() }

    val state by viewModel.state.collectAsState()
    GameSurface(Modifier.fillMaxSize(), state.session, viewModel.hasTouchScreen)
}
