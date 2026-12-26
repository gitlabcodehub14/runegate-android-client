package com.runegate.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private val Ink = Color(0xFF17251F)
private val Forest = Color(0xFF253C31)
private val Gold = Color(0xFFE1B45B)
private val Paper = Color(0xFFF5F1E8)
private val Muted = Color(0xFF77796F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Paper) {
                    RuneGateApp()
                }
            }
        }
    }
}

private data class GameWorld(
    val id: String,
    val name: String,
    val description: String,
    val region: String,
    val status: String,
    val players: Long,
    val capacity: Long,
)

private data class LobbyState(
    val connecting: Boolean = true,
    val worlds: List<GameWorld> = emptyList(),
    val selectedWorldId: String? = null,
    val error: String? = null,
    val message: String? = null,
)

private class LobbyViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val _state = MutableStateFlow(LobbyState())
    val state = _state.asStateFlow()
    private var worldListener: com.google.firebase.firestore.ListenerRegistration? = null

    init {
        auth.signInAnonymously()
            .addOnSuccessListener {
                _state.update { it.copy(connecting = false) }
                listenForWorlds()
            }
            .addOnFailureListener { exception ->
                _state.update {
                    it.copy(
                        connecting = false,
                        error = "Could not connect to Firebase: ${exception.localizedMessage ?: "unknown error"}",
                    )
                }
            }
    }

    private fun listenForWorlds() {
        worldListener = firestore.collection("worlds")
            .orderBy("name")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _state.update { it.copy(error = describeFirestoreError(error)) }
                    return@addSnapshotListener
                }

                val worlds = snapshot?.documents.orEmpty().map { document ->
                    GameWorld(
                        id = document.id,
                        name = document.getString("name") ?: document.id,
                        description = document.getString("description") ?: "",
                        region = document.getString("region") ?: "Unknown region",
                        status = document.getString("status") ?: "offline",
                        players = document.getLong("players") ?: 0,
                        capacity = document.getLong("capacity") ?: 0,
                    )
                }
                _state.update { current ->
                    val selectedStillExists = worlds.any { it.id == current.selectedWorldId }
                    current.copy(
                        worlds = worlds,
                        selectedWorldId = if (selectedStillExists) current.selectedWorldId else worlds.firstOrNull()?.id,
                        error = null,
                    )
                }
            }
    }

    fun selectWorld(id: String) {
        _state.update { it.copy(selectedWorldId = id, message = null) }
    }

    fun enterWorld() {
        val worldId = _state.value.selectedWorldId ?: return
        val userId = auth.currentUser?.uid ?: return
        firestore.collection("presence").document(userId)
            .set(
                mapOf(
                    "worldId" to worldId,
                    "joinedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .addOnSuccessListener {
                _state.update { it.copy(message = "Lobby presence updated. Game connection is not included.") }
            }
            .addOnFailureListener { exception ->
                _state.update {
                    it.copy(error = "Could not join this lobby: ${exception.localizedMessage ?: "unknown error"}")
                }
            }
    }

    override fun onCleared() {
        worldListener?.remove()
        super.onCleared()
    }

    private fun describeFirestoreError(error: FirebaseFirestoreException): String =
        "Could not load worlds: ${error.localizedMessage ?: error.code.name}"
}

@Composable
private fun RuneGateApp(lobby: LobbyViewModel = viewModel()) {
    val state by lobby.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("R", color = Gold, fontSize = 30.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("RUNEGATE", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("PRIVATE WORLD LOBBY", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("●", color = if (state.error == null && !state.connecting) Color(0xFF528C58) else Muted)
            Spacer(Modifier.width(5.dp))
            Text(if (state.connecting) "CONNECTING" else "FIREBASE", color = Muted, fontSize = 10.sp)
        }

        Spacer(Modifier.height(28.dp))
        Text("Your next", color = Ink, fontSize = 31.sp, fontWeight = FontWeight.Light)
        Text("adventure awaits.", color = Ink, fontSize = 31.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Choose a world to see its lobby details.", color = Muted, fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))

        if (state.error != null) {
            NoticeCard(state.error!!, isError = true)
            Spacer(Modifier.height(12.dp))
        }
        if (state.message != null) {
            NoticeCard(state.message!!, isError = false)
            Spacer(Modifier.height(12.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("AVAILABLE WORLDS", color = Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
            Spacer(Modifier.weight(1f))
            Text("${state.worlds.size} LISTED", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(10.dp))

        when {
            state.connecting -> {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = Forest)
                    Spacer(Modifier.height(12.dp))
                    Text("Connecting to the lobby…", color = Muted)
                }
            }
            state.worlds.isEmpty() -> EmptyWorlds()
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.worlds, key = GameWorld::id) { world ->
                        WorldCard(
                            world = world,
                            selected = world.id == state.selectedWorldId,
                            onClick = { lobby.selectWorld(world.id) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = lobby::enterWorld,
                    enabled = state.selectedWorldId != null,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Forest, contentColor = Color.White),
                ) {
                    Text("ENTER LOBBY", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun WorldCard(world: GameWorld, selected: Boolean, onClick: () -> Unit) {
    val cardColor = if (selected) Forest else Color.White
    val primary = if (selected) Color.White else Ink
    val secondary = if (selected) Color(0xFFC9D4CC) else Muted

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(world.name, color = primary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(
                world.status.uppercase(),
                color = if (world.status.equals("online", ignoreCase = true)) Gold else secondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(world.description.ifBlank { world.region }, color = secondary, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Row {
            Text(world.region, color = secondary, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text("${world.players} / ${world.capacity} players", color = secondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun EmptyWorlds() {
    Column(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("No worlds listed yet", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Add world documents to the Firestore worlds collection to publish them here.",
            color = Muted,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun NoticeCard(message: String, isError: Boolean) {
    Text(
        text = message,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isError) Color(0xFFFFE5E0) else Color(0xFFE3EDDF), RoundedCornerShape(12.dp))
            .padding(12.dp),
        color = if (isError) Color(0xFF8F3425) else Forest,
        fontSize = 12.sp,
    )
}
