package com.greenchoice.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenchoice.app.model.ChatMessage
import com.greenchoice.app.model.MockData
import com.greenchoice.app.ui.theme.BorderColor
import com.greenchoice.app.ui.theme.DarkText
import com.greenchoice.app.ui.theme.DeepTeal
import com.greenchoice.app.ui.theme.DustyBlue
import com.greenchoice.app.ui.theme.DustyBlueTint
import com.greenchoice.app.ui.theme.IceBlue
import com.greenchoice.app.ui.theme.PureWhite
import com.greenchoice.app.ui.theme.RichMint
import com.greenchoice.app.ui.theme.RichMintTint
import com.greenchoice.app.ui.theme.SecondaryText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AskScreen() {
    var inputText by remember { mutableStateOf("") }
    var isAiTyping by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                id = "m0",
                text = "Welcome to GreenChoice AI! Ask me anything about materials, product recyclability, carbon footprints, or greener swaps.",
                isFromUser = false,
                timestamp = "Just now"
            )
        )
    }

    fun sendUserMessage(text: String) {
        if (text.isBlank()) return
        val userMsg = ChatMessage(
            id = System.currentTimeMillis().toString(),
            text = text,
            isFromUser = true,
            timestamp = "Just now"
        )
        messages.add(userMsg)
        inputText = ""
        isAiTyping = true

        coroutineScope.launch {
            delay(1200) // Simulate AI reasoning time
            val aiResponse = generateDemoResponse(text)
            messages.add(
                ChatMessage(
                    id = (System.currentTimeMillis() + 1).toString(),
                    text = aiResponse,
                    isFromUser = false,
                    timestamp = "Just now"
                )
            )
            isAiTyping = false
            listState.animateScrollToItem(messages.size)
        }
    }

    LaunchedEffect(messages.size) {
        listState.animateScrollToItem(messages.size)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IceBlue)
    ) {
        // 1. Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DeepTeal),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "✨", fontSize = 18.sp)
            }
            Column {
                Text(
                    text = "Ask GreenChoice",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepTeal,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Your personal sustainable shopping advisor",
                    fontSize = 12.sp,
                    color = SecondaryText
                )
            }
        }

        // 2. Chat messages and welcome section
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp)
        ) {
            // Welcome Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = RichMintTint),
                    border = BorderStroke(1.dp, BorderColor)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(text = "🌱", fontSize = 20.sp)
                            Text(
                                text = "Hi! I'm GreenChoice AI",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = DeepTeal
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Ask me anything about sustainable shopping. I can help you discover greener alternatives and make better product choices.",
                            fontSize = 13.sp,
                            color = DarkText,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Suggested Question Chips
            item {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = "Suggested Questions",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SecondaryText,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(MockData.suggestedQuestions) { question ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(PureWhite)
                                    .border(BorderStroke(1.dp, BorderColor), RoundedCornerShape(14.dp))
                                    .clickable { sendUserMessage(question) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = question,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = DeepTeal
                                )
                            }
                        }
                    }
                }
            }

            // Message Bubbles
            items(messages, key = { it.id }) { msg ->
                ChatBubble(message = msg)
            }

            // Typing Indicator
            if (isAiTyping) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = DeepTeal,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "GreenChoice AI is thinking...",
                            fontSize = 12.sp,
                            color = SecondaryText,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 3. Message Input Area
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = "Ask about packaging, ingredients, or swaps...",
                            fontSize = 12.sp,
                            color = SecondaryText
                        )
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = IceBlue,
                        unfocusedContainerColor = IceBlue,
                        disabledContainerColor = IceBlue,
                        focusedBorderColor = DeepTeal,
                        unfocusedBorderColor = BorderColor
                    )
                )

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (inputText.isNotBlank()) DeepTeal else DustyBlue)
                        .clickable(enabled = inputText.isNotBlank() && !isAiTyping) {
                            sendUserMessage(inputText)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Send",
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ChatBubble(message: ChatMessage) {
    val isUser = message.isFromUser

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(DeepTeal),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "🌿", fontSize = 13.sp)
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    )
                )
                .background(if (isUser) DeepTeal else PureWhite)
                .border(
                    BorderStroke(1.dp, if (isUser) DeepTeal else BorderColor),
                    RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.text,
                fontSize = 13.sp,
                color = if (isUser) PureWhite else DarkText,
                lineHeight = 18.sp
            )
        }
    }
}

private fun generateDemoResponse(prompt: String): String {
    val lower = prompt.lowercase()
    return when {
        lower.contains("sustainable") || lower.contains("eco-score") -> {
            "An eco-score takes into account lifecycle carbon footprint, water use, raw material sustainability, and end-of-life biodegradability. Products scoring Grade A+ typically avoid single-use plastics and have zero-emission distribution."
        }
        lower.contains("plastic") || lower.contains("reduce") -> {
            "Top tips for reducing plastic: 1) Swap to solid shampoo and body bars, 2) Use ultra-concentrated dissolvable detergent sheets, 3) Switch to compostable bamboo toothbrushes, and 4) Carry reusable organic cotton mesh bags."
        }
        lower.contains("alternative") || lower.contains("swap") -> {
            "For laundry, switching from bulky liquid jugs to dissolvable eco-sheets cuts shipping emissions by 80%. For personal care, solid bars eliminate up to 3 plastic bottles per unit!"
        }
        lower.contains("material") -> {
            "Fast-growing renewable materials like MOSO bamboo, unbleached kraft paper, and post-consumer recycled glass offer the lowest ecological impact. Avoid mixed multi-layer plastic packaging as it cannot be mechanically recycled."
        }
        else -> {
            "That's a thoughtful sustainability question! GreenChoice analyzes materials, packaging recyclability, and production emissions. Our recommendation is to prioritize certified biodegradable components and concentrated solid formulas to minimize shipping emissions."
        }
    }
}
