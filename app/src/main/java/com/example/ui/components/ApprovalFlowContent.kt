package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AppViewModel
import com.example.data.ApprovalRequest
import kotlinx.coroutines.delay

enum class FlowStage {
    YOAN_REQUEST,           // Yoan writes the request letter
    YOAN_EXTENSION_REQUEST, // Yoan requests extension (grace period)
    SEGO_REVIEW,            // Sego approves or denies the letter
    YOAN_APPROVAL           // Yoan views "Approval granted" and counts down 3s to redirect
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ApprovalFlowContent(
    packageName: String,
    appName: String,
    viewModel: AppViewModel,
    onRequestSent: (Long) -> Unit = {},
    onApproved: () -> Unit = {},
    onDismissed: () -> Unit = {}
) {
    val context = LocalContext.current
    var isInitialized by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf<FlowStage?>(null) }
    var currentRequestId by remember { mutableStateOf<Long?>(null) }

    // Yoan Form State
    var requestReason by remember { mutableStateOf("") }
    var benefit1 by remember { mutableStateOf("") }
    var benefit2 by remember { mutableStateOf("") }
    var benefit3 by remember { mutableStateOf("") }
    var requestedDurationMinutesStr by remember { mutableStateOf("15") }
    var requestedDurationMinutes by remember { mutableStateOf(15) }
    var isExtension by remember { mutableStateOf(false) }
    var extensionMinutes by remember { mutableStateOf("15") }

    var activeRequest by remember { mutableStateOf<ApprovalRequest?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    // Countdown state for stage 3
    var countdownSeconds by remember { mutableStateOf(3) }

    LaunchedEffect(packageName) {
        val pendingReq = viewModel.getPendingRequest(packageName)
        if (pendingReq != null) {
            currentRequestId = pendingReq.id
            activeRequest = pendingReq
            requestReason = pendingReq.requestReason
            benefit1 = pendingReq.benefit1
            benefit2 = pendingReq.benefit2
            benefit3 = pendingReq.benefit3
            requestedDurationMinutes = pendingReq.requestedDurationMinutes
            requestedDurationMinutesStr = pendingReq.requestedDurationMinutes.toString()
            isExtension = pendingReq.isExtension
            stage = FlowStage.SEGO_REVIEW
        } else {
            val approvedReq = viewModel.getActiveApprovedRequest(packageName)
            if (approvedReq != null) {
                val elapsed = System.currentTimeMillis() - approvedReq.timestamp
                val limit = approvedReq.requestedDurationMinutes * 60 * 1000L
                val graceLimit = limit + 15 * 60 * 1000L // 15 minutes grace period
                if (elapsed < limit) {
                    onApproved()
                } else if (elapsed < graceLimit) {
                    currentRequestId = approvedReq.id
                    activeRequest = approvedReq
                    requestReason = approvedReq.requestReason
                    benefit1 = approvedReq.benefit1
                    benefit2 = approvedReq.benefit2
                    benefit3 = approvedReq.benefit3
                    requestedDurationMinutes = approvedReq.requestedDurationMinutes
                    stage = FlowStage.YOAN_EXTENSION_REQUEST
                } else {
                    viewModel.updateRequestStatus(approvedReq.id, "EXPIRED")
                    stage = FlowStage.YOAN_REQUEST
                }
            } else {
                stage = FlowStage.YOAN_REQUEST
            }
        }
        isInitialized = true
    }

    // Trigger redirection on the 3-second countdown
    if (stage == FlowStage.YOAN_APPROVAL) {
        LaunchedEffect(Unit) {
            while (countdownSeconds > 0) {
                delay(1000)
                countdownSeconds--
            }
            // Execute actual package launcher redirection
            try {
                val pm = context.packageManager
                val launchIntent = pm.getLaunchIntentForPackage(packageName)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(launchIntent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            onApproved()
        }
    }

    if (!isInitialized || stage == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFDF8F3)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFDF8F3)) // Natural Ivory Canvas
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = stage!!,
            transitionSpec = {
                slideInVertically { height -> height } + fadeIn() togetherWith
                        slideOutVertically { height -> -height } + fadeOut()
            },
            label = "StageTransition"
        ) { currentStage ->
            when (currentStage) {
                FlowStage.YOAN_REQUEST -> {
                    YoanRequestForm(
                        appName = appName,
                        requestReason = requestReason,
                        onRequestReasonChange = { requestReason = it; formError = null },
                        benefit1 = benefit1,
                        onBenefit1Change = { benefit1 = it; formError = null },
                        benefit2 = benefit2,
                        onBenefit2Change = { benefit2 = it; formError = null },
                        benefit3 = benefit3,
                        onBenefit3Change = { benefit3 = it; formError = null },
                        requestedDurationMinutesStr = requestedDurationMinutesStr,
                        onRequestedDurationMinutesChange = { requestedDurationMinutesStr = it; formError = null },
                        formError = formError,
                        onSend = {
                            val duration = requestedDurationMinutesStr.toIntOrNull()
                            if (requestReason.isBlank() || benefit1.isBlank() || benefit2.isBlank() || benefit3.isBlank()) {
                                formError = "Please complete all parts of the letter for Sego's review."
                            } else if (duration == null || duration <= 0) {
                                formError = "Please enter a valid requested unlock duration in minutes."
                            } else {
                                viewModel.sendApprovalRequest(
                                    packageName = packageName,
                                    appName = appName,
                                    reason = requestReason,
                                    b1 = benefit1,
                                    b2 = benefit2,
                                    b3 = benefit3,
                                    requestedDurationMinutes = duration,
                                    onSuccess = { reqId ->
                                        currentRequestId = reqId
                                        requestedDurationMinutes = duration
                                        onRequestSent(reqId)
                                        stage = FlowStage.SEGO_REVIEW
                                    }
                                )
                            }
                        },
                        onCancel = onDismissed
                    )
                }
                FlowStage.YOAN_EXTENSION_REQUEST -> {
                    YoanExtensionRequestForm(
                        appName = appName,
                        extensionMinutes = extensionMinutes,
                        onExtensionMinutesChange = { extensionMinutes = it; formError = null },
                        formError = formError,
                        onAskSego = {
                            val mins = extensionMinutes.toIntOrNull()
                            if (mins == null || mins <= 0) {
                                formError = "Please enter a valid requested duration in minutes."
                            } else {
                                currentRequestId?.let { id ->
                                    viewModel.requestExtension(id, mins)
                                    isExtension = true
                                    requestedDurationMinutes = mins
                                    stage = FlowStage.SEGO_REVIEW
                                }
                            }
                        },
                        onLeave = {
                            currentRequestId?.let { id ->
                                viewModel.updateRequestStatus(id, "EXPIRED")
                            }
                            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_HOME)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(homeIntent)
                            onDismissed()
                        }
                    )
                }
                FlowStage.SEGO_REVIEW -> {
                    SegoReviewDesk(
                        appName = appName,
                        requestReason = requestReason,
                        benefit1 = benefit1,
                        benefit2 = benefit2,
                        benefit3 = benefit3,
                        isExtension = isExtension,
                        requestedDurationMinutes = requestedDurationMinutes,
                        onApprove = {
                            currentRequestId?.let { id ->
                                viewModel.updateRequestStatus(id, "APPROVED")
                            }
                            stage = FlowStage.YOAN_APPROVAL
                        },
                        onDeny = {
                            currentRequestId?.let { id ->
                                viewModel.updateRequestStatus(id, "EXPIRED")
                            }
                            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_HOME)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(homeIntent)
                            onDismissed()
                        }
                    )
                }
                FlowStage.YOAN_APPROVAL -> {
                    YoanApprovalScreen(
                        appName = appName,
                        countdownSeconds = countdownSeconds
                    )
                }
            }
        }
    }
}

@Composable
fun YoanRequestForm(
    appName: String,
    requestReason: String,
    onRequestReasonChange: (String) -> Unit,
    benefit1: String,
    onBenefit1Change: (String) -> Unit,
    benefit2: String,
    onBenefit2Change: (String) -> Unit,
    benefit3: String,
    onBenefit3Change: (String) -> Unit,
    requestedDurationMinutesStr: String,
    onRequestedDurationMinutesChange: (String) -> Unit,
    formError: String?,
    onSend: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background) // Clean Natural Tones backdrop
    ) {
        // Simple elegant top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "Request Access",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = FontFamily.SansSerif
            )
            // Sego avatar accent representation
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4A635D)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "S",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Main content
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header tag row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFD8E5E1)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = "",
                                tint = Color(0xFF3F4946)
                            )
                        }
                        Column {
                            Text(
                                text = "Request Approval",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4A635D),
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "App: $appName • Priority High",
                                fontSize = 12.sp,
                                color = Color(0xFF707976)
                            )
                        }
                    }

                    // Dear Sego Greeting
                    Text(
                        text = "Dear Sego,",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF4A635D)
                    )

                    // Letter Reason Input Container
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "I am writing to willingly request approval to",
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 22.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Reason Input Styled to look like a elegant dashed paper line
                        OutlinedTextField(
                            value = requestReason,
                            onValueChange = onRequestReasonChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("request_reason_input"),
                            placeholder = { Text("e.g. check urgent dinner plans or message updates...", fontStyle = FontStyle.Italic, fontSize = 14.sp) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, fontStyle = FontStyle.Italic),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            maxLines = 3
                        )
                    }

                    // Benefits Prompt Header
                    Text(
                        text = "Allow me to explain the potential benefits:",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )

                    // Nesting the inputs elegantly with a soft left light-sage vertical divider
                    Row(modifier = Modifier.fillMaxWidth()) {
                        // Left-side line
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(240.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        )
                        Spacer(modifier = Modifier.width(12.dp))

                        // Benefits inputs
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Benefit item 1
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "1.",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 14.sp,
                                    modifier = Modifier.width(18.dp)
                                )
                                OutlinedTextField(
                                    value = benefit1,
                                    onValueChange = onBenefit1Change,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("benefit_1_input"),
                                    placeholder = { Text("Benefit 1", fontSize = 13.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                    shape = RoundedCornerShape(8.dp),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                                )
                            }

                            // Benefit item 2
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "2.",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 14.sp,
                                    modifier = Modifier.width(18.dp)
                                )
                                OutlinedTextField(
                                    value = benefit2,
                                    onValueChange = onBenefit2Change,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("benefit_2_input"),
                                    placeholder = { Text("Benefit 2", fontSize = 13.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                    shape = RoundedCornerShape(8.dp),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                                )
                            }

                            // Benefit item 3
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "3.",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 14.sp,
                                    modifier = Modifier.width(18.dp)
                                )
                                OutlinedTextField(
                                    value = benefit3,
                                    onValueChange = onBenefit3Change,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("benefit_3_input"),
                                    placeholder = { Text("Benefit 3", fontSize = 13.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                    shape = RoundedCornerShape(8.dp),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                                )
                            }

                            // Requested Unlock Duration
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "How long should this app stay unlocked (minutes)?",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 18.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = requestedDurationMinutesStr,
                                    onValueChange = onRequestedDurationMinutesChange,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("requested_duration_input"),
                                    placeholder = { Text("15", fontSize = 13.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                    shape = RoundedCornerShape(8.dp),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        imeAction = ImeAction.Done,
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                    )
                                )
                            }
                        }
                    }

                    // Letter End closing remarks
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "I appreciate your time and attention to this matter.",
                        fontSize = 15.sp,
                        color = Color(0xFF191C1B),
                        lineHeight = 22.sp
                    )

                    Column {
                        Text(
                            text = "Sincerely,",
                            fontSize = 15.sp,
                            color = Color(0xFF191C1B)
                        )
                        Text(
                            text = "Yoan (the human)",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF4A635D)
                        )
                    }
                }
            }

            if (formError != null) {
                Text(
                    text = formError,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            // Small aesthetic visual progress dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF4A635D))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD8E5E1))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD8E5E1))
                )
            }
        }

        // Actions bottom section (Matches design Buttons styling)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color(0xFF4A635D)
                ),
                shape = RoundedCornerShape(100),
                border = BorderStroke(1.dp, Color(0xFF707976))
            ) {
                Text(
                    text = "Cancel",
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                )
            }

            Button(
                onClick = onSend,
                modifier = Modifier
                    .weight(1.3f)
                    .height(56.dp)
                    .testTag("send_request_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4A635D),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(100),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Send Request",
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
fun SegoReviewDesk(
    appName: String,
    requestReason: String,
    benefit1: String,
    benefit2: String,
    benefit3: String,
    isExtension: Boolean,
    requestedDurationMinutes: Int,
    onApprove: () -> Unit,
    onDeny: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background) // Clean Natural Tones backdrop
    ) {
        // Applet Banner Sego View header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF4A635D)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SupervisorAccount,
                    contentDescription = "",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Sego Decision Desk",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isExtension) "EXTENSION" else "PENDING",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isExtension) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Extension Request",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Yoan is requesting to extend access to $appName for another $requestedDurationMinutes minutes.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFD8E5E1)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = "",
                                tint = Color(0xFF3F4946)
                            )
                        }
                        Column {
                            Text(
                                text = "Request Details",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF4A635D),
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Requested Unlock Duration: $requestedDurationMinutes minutes",
                                fontSize = 12.sp,
                                color = Color(0xFF707976)
                            )
                        }
                    }

                    Text(
                        text = "Dear Sego,",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = "I am writing to willingly request approval to",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Draft display reason
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), RoundedCornerShape(12.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = requestReason.ifBlank { "(No request details filled)" },
                            fontSize = 14.sp,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Allow me to explain the potential benefits:",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Benefits Left Bar
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(110.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "1. $benefit1",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "2. $benefit2",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "3. $benefit3",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "I appreciate your time and attention to this matter.\n\nSincerely,\nYoan (the human)",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 22.sp
                    )
                }
            }
        }

        // Command decision button keys
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDeny,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("deny_button"),
                border = BorderStroke(1.dp, Color(0xFFFF8A80)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color(0xFFC62828)
                ),
                shape = RoundedCornerShape(100)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Deny",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Button(
                onClick = onApprove,
                modifier = Modifier
                    .weight(1.3f)
                    .height(56.dp)
                    .testTag("approve_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(100)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Approve",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
fun YoanApprovalScreen(
    appName: String,
    countdownSeconds: Int
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Elegant green leaf validation bubble icon
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = "Approval Seal Approved",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(54.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Approval granted",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Sego verified your explanation. Redirecting to $appName in standard protocol safely.",
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 22.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Countdown timer ring representing launch status
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { countdownSeconds / 3f },
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 5.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    text = "$countdownSeconds",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Launching secure link...",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun YoanExtensionRequestForm(
    appName: String,
    extensionMinutes: String,
    onExtensionMinutesChange: (String) -> Unit,
    formError: String?,
    onAskSego: () -> Unit,
    onLeave: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Access Expired",
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4A635D)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "S", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFADBD8)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = "",
                                tint = Color(0xFFC0392B)
                            )
                        }
                        Column {
                            Text(
                                text = "Time is Up!",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFC0392B),
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "App: $appName",
                                fontSize = 12.sp,
                                color = Color(0xFF707976)
                            )
                        }
                    }

                    Text(
                        text = "The approved time for $appName has run out. To continue using it, you must ask Sego for bonus minutes, or leave the app.",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 22.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "How much more time do you need?",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )

                    OutlinedTextField(
                        value = extensionMinutes,
                        onValueChange = onExtensionMinutesChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("extension_minutes_input"),
                        label = { Text("Requested extension (minutes)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Done,
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        )
                    )

                    if (formError != null) {
                        Text(
                            text = formError,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onLeave,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Text("Leave App", color = MaterialTheme.colorScheme.primary)
                        }

                        Button(
                            onClick = onAskSego,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("Ask Sego", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
