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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenchoice.app.model.MockData
import com.greenchoice.app.ui.theme.BorderColor
import com.greenchoice.app.ui.theme.DarkText
import com.greenchoice.app.ui.theme.DeepTeal
import com.greenchoice.app.ui.theme.DustyBlue
import com.greenchoice.app.ui.theme.DustyBlueTint
import com.greenchoice.app.ui.theme.IceBlue
import com.greenchoice.app.ui.theme.PureWhite
import com.greenchoice.app.ui.theme.RichMint
import com.greenchoice.app.ui.theme.RichMintText
import com.greenchoice.app.ui.theme.RichMintTint
import com.greenchoice.app.ui.theme.SecondaryText
import com.greenchoice.app.util.ScanFormatters

private val PRODUCT_SUGGESTED_QUESTIONS = listOf(
    "Why this grade?",
    "Which materials were identified?",
    "What details are missing?"
)

@Composable
fun AskScreen(viewModel: AskChatViewModel) {
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()

    val suggestions = if (state.selectedProduct != null) {
        PRODUCT_SUGGESTED_QUESTIONS
    } else {
        MockData.suggestedQuestions
    }

    LaunchedEffect(state.messages.size, state.isSending, state.errorMessage) {
        val targetIndex = (state.messages.size + 2).coerceAtLeast(0)
        listState.animateScrollToItem(targetIndex)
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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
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

            if (state.messages.isNotEmpty() || state.errorMessage != null || state.isSending) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(PureWhite)
                        .border(BorderStroke(1.dp, BorderColor), RoundedCornerShape(12.dp))
                        .clickable { viewModel.clearChat() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Clear chat",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DeepTeal
                    )
                }
            }
        }

        // 2. Selected product context card OR unavailable product banner
        state.selectedProduct?.let { product ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, DeepTeal.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = product.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!product.grade.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RichMint)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = ScanFormatters.formatGradeBadge(product.grade),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RichMintText
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Saved product details are included when you send a question.",
                            fontSize = 11.sp,
                            color = SecondaryText
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(DustyBlueTint)
                            .clickable { viewModel.removeProduct() }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Remove",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DeepTeal
                        )
                    }
                }
            }
        }

        state.unavailableNotice?.let { notice ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 8.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = DustyBlueTint),
                border = BorderStroke(1.dp, BorderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = notice,
                        fontSize = 12.sp,
                        color = DarkText,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.dismissUnavailableNotice() }) {
                        Text(text = "Dismiss", fontSize = 11.sp, color = DeepTeal, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Chat messages and welcome section
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp)
        ) {
            // Welcome Card (UI only; never included in /chat history)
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
                            text = if (state.selectedProduct != null) {
                                "Ask about this scanned product's score, materials, or missing evidence."
                            } else {
                                "Ask me anything about sustainable shopping. I can help you discover greener alternatives and make better product choices."
                            },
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
                        items(suggestions) { question ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(PureWhite)
                                    .border(BorderStroke(1.dp, BorderColor), RoundedCornerShape(14.dp))
                                    .clickable(enabled = !state.isSending) {
                                        viewModel.sendMessage(question)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = question,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (state.isSending) SecondaryText else DeepTeal
                                )
                            }
                        }
                    }
                }
            }

            // Message Bubbles
            items(state.messages, key = { it.id }) { msg ->
                ChatBubble(message = msg)
            }

            // Typing & Slow Server Indicator
            if (state.isSending) {
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        if (state.isSlow) {
                            Text(
                                text = "GreenChoice is taking a little longer. The server may be waking up.",
                                fontSize = 11.sp,
                                color = SecondaryText
                            )
                        }
                    }
                }
            }

            // Error banner + Retry
            state.errorMessage?.let { errorText ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = errorText,
                                fontSize = 12.sp,
                                color = Color(0xFF991B1B),
                                modifier = Modifier.weight(1f)
                            )
                            if (state.pendingRetryRequest != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(DeepTeal)
                                        .clickable(enabled = !state.isSending) {
                                            viewModel.retryLastMessage()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Retry",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PureWhite
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Message Input Area + AI disclaimer
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.inputText,
                        onValueChange = { viewModel.onInputChanged(it) },
                        placeholder = {
                            Text(
                                text = if (state.selectedProduct != null) {
                                    "Ask about this product..."
                                } else {
                                    "Ask about packaging, ingredients, or swaps..."
                                },
                                fontSize = 12.sp,
                                color = SecondaryText
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(18.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF172B2A),
                            unfocusedTextColor = Color(0xFF172B2A),
                            focusedContainerColor = IceBlue,
                            unfocusedContainerColor = IceBlue,
                            disabledContainerColor = IceBlue,
                            focusedBorderColor = DeepTeal,
                            unfocusedBorderColor = BorderColor
                        )
                    )

                    val canSend = state.inputText.isNotBlank() && !state.isSending
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (canSend) DeepTeal else DustyBlue)
                            .clickable(enabled = canSend) {
                                viewModel.sendMessage()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = PureWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = "AI can make mistakes. Check important product details.",
                    fontSize = 10.sp,
                    color = SecondaryText,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
fun ChatBubble(message: AskChatMessage) {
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
