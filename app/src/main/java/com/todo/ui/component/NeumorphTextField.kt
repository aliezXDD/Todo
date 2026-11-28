package com.todo.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.todo.ui.theme.MotionTokens
import com.todo.ui.theme.Neumorph
import com.todo.ui.theme.NeumorphElevation
import com.todo.ui.theme.NeumorphShapes

/**
 * 新拟态输入框 = 一块**凹陷**的材质（这是新拟态里"可输入"的标准语义）。
 * 不用描边表示聚焦，而是聚焦时再"按深一点"（depth 由 0.12 → 0）。
 *
 * 凹陷**不靠更深的底色**：这里和底部导航选中项、勾选后的待办行、面板里的预设行一样，
 * 表面色与背景完全相同，凹陷只由内阴影给出。原来给输入框单独铺了一层更暗的槽底色，
 * 在深色下那层颜色比阴影本身还抢眼，整块看起来"发黑"，和其余凹陷元素也不一致。
 *
 * [imeAction] + [onImeAction] 用来支持"键盘回车即确认"：配合 `singleLine = true` 时，
 * 键盘右下键会变成该动作（如"完成"），按下即回调 [onImeAction]。
 *
 * [minLines] / [maxLines] 用来给**多行**输入设一个高度区间（单行输入不用管它们）：
 * 内容超出行数上限后，输入框高度停在上限、文字**在框内自己上下滚动**（光标所在行始终可见），
 * 因此面板高度不会随行数无限长高。这正是"备注那种可以上下滑"的多行输入，
 * 而且滚动发生在输入框内部、由文本自身消费手势，不会和底部面板的下滑关闭打架。
 */
@Composable
fun NeumorphTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = false,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(NeumorphShapes.Small),
    elevation: NeumorphElevation = NeumorphElevation.Medium,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val depth by animateFloatAsState(
        targetValue = if (focused) 0f else 0.12f,
        animationSpec = tween(MotionTokens.ItemReveal, easing = MotionTokens.StandardEasing),
        label = "fieldDepth"
    )
    val isDark = MaterialTheme.colorScheme.onSurface.luminance() > 0.7f

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.neumorph(
            shape = shape,
            isDark = isDark,
            depth = depth,
            elevation = elevation
        ),
        textStyle = textStyle,
        shape = shape,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        interactionSource = interactionSource,
        placeholder = placeholder?.let { { Text(text = it) } },
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(
            onDone = { onImeAction?.invoke() },
            onGo = { onImeAction?.invoke() },
            onSend = { onImeAction?.invoke() },
            onSearch = { onImeAction?.invoke() }
        ),
        colors = neumorphFieldColors()
    )
}

/** [TextFieldValue] 版本：调用方需要自行控制光标位置时使用。 */
@Composable
fun NeumorphTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = false,
    shape: Shape = RoundedCornerShape(NeumorphShapes.Small),
    elevation: NeumorphElevation = NeumorphElevation.Medium,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val depth by animateFloatAsState(
        targetValue = if (focused) 0f else 0.12f,
        animationSpec = tween(MotionTokens.ItemReveal, easing = MotionTokens.StandardEasing),
        label = "fieldDepth"
    )
    val isDark = MaterialTheme.colorScheme.onSurface.luminance() > 0.7f

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.neumorph(
            shape = shape,
            isDark = isDark,
            depth = depth,
            elevation = elevation
        ),
        textStyle = textStyle,
        shape = shape,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        interactionSource = interactionSource,
        placeholder = placeholder?.let { { Text(text = it) } },
        colors = neumorphFieldColors()
    )
}

/** 容器与描边全透明：凹陷感完全由 [neumorph] 的内阴影提供。 */
@Composable
internal fun neumorphFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    disabledTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    errorContainerColor = Color.Transparent,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedBorderColor = Color.Transparent,
    unfocusedBorderColor = Color.Transparent,
    disabledBorderColor = Color.Transparent,
    errorBorderColor = Color.Transparent,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
)
