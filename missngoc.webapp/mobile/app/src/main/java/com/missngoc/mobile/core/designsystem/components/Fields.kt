package com.missngoc.mobile.core.designsystem.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/**
 * Label above the field, like the web's vertical forms (not Material's floating label). Error or hint below.
 * TalkBack reads the label as the field's name, and the error as its error.
 */
@Composable
fun LabeledField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
    error: String? = null,
    hint: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    contentType: ContentType? = null,
    focusRequester: FocusRequester? = null,
) {
    val colors = MissNgocTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.space6)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.text,
            modifier = Modifier.clearAndSetSemantics { }, // read as the field's name instead
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.buttonHeight)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .semantics {
                    contentDescription = label
                    if (contentType != null) this.contentType = contentType
                    if (error != null) error(error)
                },
            enabled = enabled,
            textStyle = MaterialTheme.typography.bodyMedium,
            leadingIcon = leadingIcon?.let {
                { Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(Dimens.fieldIcon)) }
            },
            trailingIcon = trailingIcon,
            supportingText = (error ?: hint)?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
            isError = error != null,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = true,
            shape = MissNgocTheme.shapes.field,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.text,
                unfocusedTextColor = colors.text,
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface,
                errorContainerColor = colors.surface,
                cursorColor = colors.primary,
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = colors.iconMuted,
                errorBorderColor = colors.danger,
                focusedLeadingIconColor = colors.iconMuted,
                unfocusedLeadingIconColor = colors.iconMuted,
                errorLeadingIconColor = colors.iconMuted,
                focusedTrailingIconColor = colors.iconMuted,
                unfocusedTrailingIconColor = colors.iconMuted,
                errorTrailingIconColor = colors.iconMuted,
                focusedSupportingTextColor = colors.muted,
                unfocusedSupportingTextColor = colors.muted,
                errorSupportingTextColor = colors.danger,
            ),
        )
    }
}

/**
 * Password with a show/hide button ("Hiện mật khẩu" / "Ẩn mật khẩu"). The text itself stays in the ViewModel only;
 * just the show/hide choice survives rotation.
 */
@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
    error: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    contentType: ContentType = ContentType.Password,
    focusRequester: FocusRequester? = null,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    LabeledField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        leadingIcon = leadingIcon,
        error = error,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password, imeAction = imeAction, autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onAny = { onImeAction() }),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    painterResource(if (visible) R.drawable.ic_eye_invisible else R.drawable.ic_eye),
                    contentDescription = stringResource(if (visible) R.string.hide_password else R.string.show_password),
                    modifier = Modifier.size(Dimens.fieldIcon),
                )
            }
        },
        contentType = contentType,
        focusRequester = focusRequester,
    )
}

/** Username fields: no auto-capital, no autocorrect. */
val UsernameKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Ascii,
    imeAction = ImeAction.Next,
)

@Preview(widthDp = 360)
@Composable
private fun FieldsPreview() = MissNgocTheme {
    Column(Modifier.padding(Dimens.space16), verticalArrangement = Arrangement.spacedBy(Dimens.space12)) {
        LabeledField("lan.nguyen", {}, "Tên đăng nhập", leadingIcon = R.drawable.ic_user)
        PasswordField("", {}, "Mật khẩu", leadingIcon = R.drawable.ic_lock, error = "Nhập mật khẩu")
    }
}
