package com.invex.sportkid.feature.athlete

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.invex.sportkid.core.designsystem.component.SkTextButton
import com.invex.sportkid.core.designsystem.preview.SkPreviews
import com.invex.sportkid.core.designsystem.theme.SportKidTheme
import com.invex.sportkid.core.model.FamilyRole

/** Acción de P19 sobre un miembro que pide confirmación. */
internal enum class MemberAction { Remove, TransferOwnership }

/** "Quitar acceso" y "Transferir propiedad"; cada botón anuncia a quién afecta. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemberActions(member: FamilyMember, onAction: (MemberAction) -> Unit) {
    val removeDescription = stringResource(R.string.members_remove_cd, member.name)
    val transferDescription = stringResource(R.string.members_transfer_cd, member.name)
    FlowRow(Modifier.offset(x = (-10).dp)) {
        SkTextButton(
            stringResource(R.string.members_remove),
            onClick = { onAction(MemberAction.Remove) },
            modifier = Modifier.semantics { contentDescription = removeDescription },
            color = MaterialTheme.colorScheme.error,
            textStyle = MaterialTheme.typography.labelMedium,
            leadingIcon = painterResource(R.drawable.ic_members_person_remove),
        )
        SkTextButton(
            stringResource(R.string.members_transfer),
            onClick = { onAction(MemberAction.TransferOwnership) },
            modifier = Modifier.semantics { contentDescription = transferDescription },
            color = MaterialTheme.colorScheme.primary,
            textStyle = MaterialTheme.typography.labelMedium,
            leadingIcon = painterResource(R.drawable.ic_members_key),
        )
    }
}

/**
 * Confirmación de "Quitar acceso" o "Transferir propiedad" (D-10: un solo `OWNER`; quien
 * transfiere pasa a Editor).
 */
@Composable
internal fun MemberActionDialog(
    action: MemberAction,
    member: FamilyMember,
    athleteFirstName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title: String
    val body: String
    val confirm: String
    when (action) {
        MemberAction.Remove -> {
            title = stringResource(R.string.members_remove_title, member.name)
            body = stringResource(R.string.members_remove_body, athleteFirstName)
            confirm = stringResource(R.string.members_remove)
        }
        MemberAction.TransferOwnership -> {
            title = stringResource(R.string.members_transfer_title, member.name)
            body = stringResource(R.string.members_transfer_body, member.name, athleteFirstName)
            confirm = stringResource(R.string.members_transfer_confirm)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirm,
                    color = if (action == MemberAction.Remove) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.members_cancel)) }
        },
    )
}

@SkPreviews
@Composable
private fun MemberTransferDialogPreview() = SportKidTheme {
    MemberActionDialog(
        action = MemberAction.TransferOwnership,
        member = FamilyMember("carlos", "Carlos Mendoza", "carlos.mendoza@outlook.com", FamilyRole.EDITOR),
        athleteFirstName = "Mateo",
        onConfirm = {},
        onDismiss = {},
    )
}
