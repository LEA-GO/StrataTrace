package za.co.stratatrace.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import za.co.stratatrace.mobile.R
import za.co.stratatrace.mobile.ui.theme.*

/**
 * AuthenticatedFrame provides this callback only when the current destination
 * has a real parent in the navigation back stack. Existing screens can keep
 * calling ScreenTitle without needing navigation logic in feature UI files.
 */
val LocalScreenBackAction = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun ScreenTitle(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val onBack = LocalScreenBackAction.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = WarmIvory
                    )
                }
                Spacer(Modifier.width(2.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = WarmIvory
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryText
                    )
                }
            }

            trailing?.invoke()
        }

        Spacer(Modifier.height(15.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .width(44.dp)
                    .height(3.dp)
                    .background(SignalOrange, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = BorderCarbon,
                thickness = 1.dp
            )
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = WarmIvory
    )
}

@Composable
fun StCard(
    modifier: Modifier = Modifier,
    borderColor: Color = BorderCarbon,
    containerColor: Color = SurfaceCarbon,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(15.dp)
    val base = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(containerColor)
        .border(1.dp, borderColor, shape)
    val clickableModifier = if (onClick != null) base.clickable { onClick() } else base

    Column(
        modifier = clickableModifier.padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        content = content
    )
}

@Composable
fun StField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    error: String? = null,
    onValueChange: ((String) -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (onValueChange == null) {
            StCard(
                borderColor = if (error != null) SignalOrange else BorderCarbon
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = SecondaryText)
                Spacer(Modifier.height(7.dp))
                Text(value, style = MaterialTheme.typography.bodyMedium, color = WarmIvory)
                if (!supporting.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(supporting, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
                }
            }
        } else {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(label) },
                supportingText = {
                    when {
                        error != null -> Text(error)
                        supporting != null -> Text(supporting)
                    }
                },
                isError = error != null,
                singleLine = supporting == null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceCarbon,
                    unfocusedContainerColor = SurfaceCarbon,
                    focusedBorderColor = SignalOrange,
                    unfocusedBorderColor = BorderCarbon,
                    focusedTextColor = WarmIvory,
                    unfocusedTextColor = WarmIvory,
                    focusedLabelColor = SecondaryText,
                    unfocusedLabelColor = SecondaryText,
                    cursorColor = SignalOrange
                ),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SignalOrange,
            contentColor = WarmIvory,
            disabledContainerColor = SignalOrange.copy(alpha = 0.35f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = WarmIvory,
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            softWrap = true, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = FieldOlive
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        border = BorderStroke(1.dp, accent),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmIvory),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            softWrap = true, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = FieldOlive
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = .15f))
            .border(1.dp, color.copy(alpha = .75f), RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}

@Composable
fun MetricCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = WarmIvory
) {
    StCard(modifier = modifier) {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            color = valueColor
        )
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = SecondaryText)
    }
}

@Composable
fun KeyValueRow(
    key: String,
    value: String,
    valueColor: Color = WarmIvory
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(key, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
        Spacer(Modifier.width(16.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StateFeedbackCard(
    title: String,
    message: String,
    accent: Color,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    StCard(
        modifier = modifier,
        borderColor = accent,
        containerColor = SurfaceCarbon
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = WarmIvory
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = SecondaryText
        )

        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(12.dp))
            SecondaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.fillMaxWidth(),
                accent = accent
            )
        }

        if (!secondaryActionLabel.isNullOrBlank() && onSecondaryAction != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onSecondaryAction,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = secondaryActionLabel,
                    color = SecondaryText
                )
            }
        }
    }
}

/**
 * Consistent loading state for assessed journeys. Use this instead of ad-hoc
 * progress indicators so loading feedback has the same spacing and hierarchy.
 */
@Composable
fun LoadingState(
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    StCard(
        modifier = modifier,
        borderColor = SignalOrange,
        containerColor = SurfaceCarbon
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = SignalOrange,
                strokeWidth = 3.dp
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText
                )
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    StateFeedbackCard(
        title = title,
        message = message,
        accent = SteelBlue,
        modifier = modifier,
        actionLabel = actionLabel,
        onAction = onAction
    )
}

@Composable
fun SuccessState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    StateFeedbackCard(
        title = title,
        message = message,
        accent = NormalGreen,
        modifier = modifier,
        actionLabel = actionLabel,
        onAction = onAction
    )
}

@Composable
fun ErrorState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    StateFeedbackCard(
        title = title,
        message = message,
        accent = SignalOrange,
        modifier = modifier,
        actionLabel = actionLabel,
        onAction = onAction,
        secondaryActionLabel = secondaryActionLabel,
        onSecondaryAction = onSecondaryAction
    )
}

