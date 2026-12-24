package com.vibeskoding.familiar.ui.system.icons

/**
 * The one action-to-icon map. The `when` is exhaustive without `else`, so adding a [UiAction] without an icon does not
 * compile. O(1) time and space per lookup.
 */
object ActionIcons {
    fun of(action: UiAction): FamiliarIcon = when (action) {
        UiAction.OpenTerminal -> FamiliarIcon.Terminal
        UiAction.Open -> FamiliarIcon.FileOpen
        UiAction.OpenReadOnly -> FamiliarIcon.Visibility
        UiAction.Rename, UiAction.Edit, UiAction.EditAutomatically -> FamiliarIcon.Edit
        UiAction.Discard, UiAction.Delete -> FamiliarIcon.Delete
        UiAction.Overwrite -> FamiliarIcon.FindReplace
        UiAction.Archive -> FamiliarIcon.Archive
        UiAction.Unarchive -> FamiliarIcon.Inbox
        UiAction.EndSession, UiAction.Stop -> FamiliarIcon.Stop
        UiAction.Restore -> FamiliarIcon.Undo
        UiAction.Move -> FamiliarIcon.DriveFileMove
        UiAction.Copy -> FamiliarIcon.ContentCopy
        UiAction.Details -> FamiliarIcon.Info
        UiAction.Sort -> FamiliarIcon.FormatListNumbered
        UiAction.GroupBy -> FamiliarIcon.Category
        UiAction.GroupByProject -> FamiliarIcon.AccountTree
        UiAction.BackgroundOnly -> FamiliarIcon.Layers
        UiAction.Refresh -> FamiliarIcon.Refresh
        UiAction.Computers -> FamiliarIcon.Computer
        UiAction.Settings -> FamiliarIcon.Settings
        UiAction.Mention -> FamiliarIcon.AlternateEmail
        UiAction.Command -> FamiliarIcon.DataObject
        UiAction.AttachFile -> FamiliarIcon.NoteAdd
        UiAction.AttachPhoto -> FamiliarIcon.Image
        UiAction.Files -> FamiliarIcon.FolderOpen
        UiAction.Changes -> FamiliarIcon.CompareArrows
        UiAction.RecentOutput -> FamiliarIcon.Output
        UiAction.ApprovalHistory -> FamiliarIcon.History
        UiAction.MoreActions -> FamiliarIcon.MoreHoriz
        UiAction.NewSession -> FamiliarIcon.Add
        UiAction.SaveAs -> FamiliarIcon.SaveAs
        UiAction.Save -> FamiliarIcon.Save
        UiAction.Share -> FamiliarIcon.Share
        UiAction.ShowAll -> FamiliarIcon.UnfoldMore
        UiAction.Help -> FamiliarIcon.Help
        UiAction.Connect, UiAction.BackgroundConnection -> FamiliarIcon.Power
        UiAction.Disconnect -> FamiliarIcon.LinkOff
        UiAction.LockNow -> FamiliarIcon.Lock
        UiAction.Search -> FamiliarIcon.Search
        UiAction.Filter -> FamiliarIcon.FilterList
        UiAction.Close -> FamiliarIcon.Close
        UiAction.Allow -> FamiliarIcon.Check
        UiAction.Deny -> FamiliarIcon.Block
        UiAction.Model -> FamiliarIcon.Memory
        UiAction.Effort -> FamiliarIcon.Speed
        UiAction.PlanMode -> FamiliarIcon.Checklist
        UiAction.Theme, UiAction.ThemeDark -> FamiliarIcon.Contrast
        UiAction.ThemeLight -> FamiliarIcon.Lightbulb
        UiAction.ThemeSystem -> FamiliarIcon.Mobile
        UiAction.Density -> FamiliarIcon.DensityMedium
        UiAction.Notifications -> FamiliarIcon.Notifications
        UiAction.Keyboard -> FamiliarIcon.Keyboard
        UiAction.Shortcuts -> FamiliarIcon.KeyboardTab
        UiAction.Storage -> FamiliarIcon.Database
        UiAction.Language -> FamiliarIcon.Language
        UiAction.Updates -> FamiliarIcon.CloudDownload
        UiAction.Security, UiAction.AskBeforeEdits -> FamiliarIcon.Shield
        UiAction.Sessions -> FamiliarIcon.List
        UiAction.AutoMode -> FamiliarIcon.RocketLaunch
        UiAction.BypassPermissions -> FamiliarIcon.LockOpen
        UiAction.Diagnostics -> FamiliarIcon.EcgHeart
        UiAction.Paste -> FamiliarIcon.ContentPaste
        UiAction.PageUp -> FamiliarIcon.KeyboardDoubleArrowUp
        UiAction.PageDown -> FamiliarIcon.KeyboardDoubleArrowDown
        UiAction.LargerText -> FamiliarIcon.TextIncrease
        UiAction.SmallerText -> FamiliarIcon.TextDecrease
        UiAction.Kill -> FamiliarIcon.Block
        UiAction.Restart -> FamiliarIcon.Refresh
        UiAction.Dismiss -> FamiliarIcon.Close
        UiAction.Pin -> FamiliarIcon.Keep
        UiAction.Group -> FamiliarIcon.Folder
        UiAction.Compact -> FamiliarIcon.UnfoldLess
    }
}
