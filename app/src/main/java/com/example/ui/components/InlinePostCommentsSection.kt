package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Comment
import com.example.data.model.UserProfile
import com.example.util.MediaAssets

private const val COLLAPSED_PREVIEW_COUNT = 2

@Composable
fun InlinePostCommentsSection(
    postId: String,
    comments: List<Comment>,
    totalCommentsCount: Long,
    currentUser: UserProfile?,
    currentUserId: String,
    isDetailMode: Boolean = false,
    onSubmitComment: (String) -> Unit,
    onDeleteComment: ((Comment) -> Unit)? = null,
    onToggleCommentLike: ((Comment) -> Unit)? = null,
    onExpandComments: (() -> Unit)? = null,
    onAuthorClick: (userId: String, username: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var expanded by remember(postId, isDetailMode) { mutableStateOf(isDetailMode) }
    var commentDraft by remember(postId) { mutableStateOf("") }
    var pendingDeleteComment by remember { mutableStateOf<Comment?>(null) }

    val effectiveCount = maxOf(totalCommentsCount, comments.size.toLong())

    LaunchedEffect(postId, isDetailMode, totalCommentsCount) {
        if (isDetailMode && totalCommentsCount > 0L && comments.isEmpty()) {
            onExpandComments?.invoke()
        }
    }

    fun submitDraft() {
        val trimmed = commentDraft.trim()
        if (trimmed.isNotEmpty()) {
            onSubmitComment(trimmed)
            commentDraft = ""
            expanded = true
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("inline_comments_section_$postId")
    ) {
        if (effectiveCount > 0L || comments.isNotEmpty()) {
            val shouldShowToggle = effectiveCount > COLLAPSED_PREVIEW_COUNT ||
                (comments.isEmpty() && effectiveCount > 0L)

            if (shouldShowToggle) {
                val toggleLabel = if (expanded) {
                    stringResource(R.string.hide_comments_action)
                } else {
                    "View all $effectiveCount ${if (effectiveCount == 1L) "comment" else "comments"}"
                }
                Text(
                    text = toggleLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val next = !expanded
                            expanded = next
                            if (next) {
                                onExpandComments?.invoke()
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("toggle_comments_$postId")
                )
            }

            val visibleComments = remember(comments, expanded) {
                if (expanded || comments.size <= COLLAPSED_PREVIEW_COUNT) {
                    comments
                } else {
                    comments.takeLast(COLLAPSED_PREVIEW_COUNT)
                }
            }

            if (visibleComments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        visibleComments.forEach { comment ->
                            InlineCommentItemRow(
                                comment = comment,
                                isOwnComment = comment.userId == currentUserId && currentUserId.isNotBlank(),
                                onAuthorClick = {
                                    if (comment.userId.isNotBlank()) {
                                        onAuthorClick(comment.userId, comment.authorUsername)
                                    }
                                },
                                onLikeClick = onToggleCommentLike?.let { callback ->
                                    { callback(comment) }
                                },
                                onDeleteClick = if (
                                    onDeleteComment != null &&
                                    comment.userId == currentUserId &&
                                    currentUserId.isNotBlank() &&
                                    !comment.id.startsWith("pending_")
                                ) {
                                    { pendingDeleteComment = comment }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }
            } else if (expanded && effectiveCount > 0L) {
                Text(
                    text = "Loading comments...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Inline Comment Composer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LumaAvatar(
                username = currentUser?.username ?: "momi",
                avatarKey = currentUser?.avatarKey ?: "avatar_aria",
                avatarData = currentUser?.avatarData,
                avatarUrl = currentUser?.avatarUrl,
                size = 30.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedTextField(
                value = commentDraft,
                onValueChange = { if (it.length <= 500) commentDraft = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.write_comment_placeholder),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                textStyle = MaterialTheme.typography.bodyMedium,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("inline_comment_input_$postId")
            )
            Spacer(modifier = Modifier.width(6.dp))
            val canSubmit = commentDraft.isNotBlank()
            IconButton(
                onClick = { submitDraft() },
                enabled = canSubmit,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(
                        if (canSubmit) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                    .size(40.dp)
                    .testTag("inline_comment_send_$postId")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.post_comment_action),
                    tint = if (canSubmit) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    pendingDeleteComment?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteComment = null },
            title = {
                Text(
                    text = stringResource(R.string.delete_comment_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.delete_comment_message),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteComment = null
                        onDeleteComment?.invoke(target)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_comment_button")
                ) {
                    Text(
                        text = stringResource(R.string.delete_action),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteComment = null },
                    modifier = Modifier.testTag("cancel_delete_comment_button")
                ) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        )
    }
}

@Composable
private fun InlineCommentItemRow(
    comment: Comment,
    isOwnComment: Boolean,
    onAuthorClick: () -> Unit,
    onLikeClick: (() -> Unit)?,
    onDeleteClick: (() -> Unit)?
) {
    val isPending = comment.id.startsWith("pending_")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("inline_comment_row_${comment.id}"),
        verticalAlignment = Alignment.Top
    ) {
        Box(modifier = Modifier.padding(top = 4.dp)) {
            LumaAvatar(
                username = comment.authorUsername,
                avatarKey = comment.authorAvatarKey,
                avatarData = comment.authorAvatarData,
                avatarUrl = comment.authorAvatarUrl,
                size = 28.dp,
                onClick = if (comment.userId.isNotBlank()) onAuthorClick else null
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = comment.userId.isNotBlank(), onClick = onAuthorClick)
                .padding(vertical = 2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = comment.authorUsername.ifBlank { "momi.user" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isPending) "Posting..." else MediaAssets.formatRelativeTime(comment.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isOwnComment && !isPending) {
                    Text(
                        text = "You",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (!isPending && onLikeClick != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onLikeClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("like_inline_comment_${comment.id}")
                ) {
                    Icon(
                        imageVector = if (comment.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = stringResource(R.string.like_comment_cd),
                        tint = if (comment.isLiked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (comment.likesCount > 0L) {
                    Text(
                        text = MediaAssets.formatCompactCount(comment.likesCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }
            }
        }

        if (onDeleteClick != null) {
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_inline_comment_${comment.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.delete_comment_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}
