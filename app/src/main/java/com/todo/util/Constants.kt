package com.todo.util

object Constants {
    const val DATABASE_NAME = "todo_database"
    const val THEME_MODE_KEY = "theme_mode"
    const val THEME_MODE_SYSTEM = "system"
    const val THEME_MODE_LIGHT = "light"
    const val THEME_MODE_DARK = "dark"
    const val ARCHIVE_PREFERENCES_NAME = "archive_preferences"
    const val LAST_ARCHIVE_DATE_KEY = "last_archive_date"
    const val NOTE_PREFERENCES_NAME = "note_preferences"
    const val NOTE_CONTENT_KEY = "note_content"
    const val AVATAR_PREFERENCES_NAME = "avatar_preferences"

    /**
     * 自定义头像的"版本号"（从 0 起，每次保存 +1）。
     *
     * 头像图片本身存在 `filesDir/avatar.png`，这里只存一个计数：只有它变了 Flow 才会重新发射。
     * 0 表示没有自定义头像 —— 此时显示内置的 `avatar_default`。
     */
    const val AVATAR_REVISION_KEY = "avatar_revision"

    const val DATE_PATTERN = "yyyy-MM-dd"
    const val DAILY_ARCHIVE_WORK_NAME = "daily_archive"

    /**
     * 往日记录（历史页）保留并展示的天数。
     *
     * 它**只决定展示窗口**：数据本身能留多久由 [com.todo.domain.usecase.CleanupUseCase] 的
     * 搬移阈值决定（那边更短就会让这里取不满）。两处需要一起看，见那个用例的说明。
     */
    const val HISTORY_WINDOW_DAYS = 30

    /**
     * 待办在 `todos` 表里保留的天数：超过这个天数的待办会被自动搬进回收站。
     *
     * 这是**数据保留**策略（回收站里再留 30 天，之后才真正删除），与历史页的展示窗口是两个概念，
     * 但两者必须匹配：展示窗口比它长时，历史页只会取到不满的天数。
     *
     * 取 30 与 [HISTORY_WINDOW_DAYS] 一致：历史页要能看到最近 30 天，数据就得留 30 天。
     */
    const val TODO_RETENTION_DAYS = 30

    /**
     * 待办内容输入框的行数上限（添加 / 编辑两处共用同一个值）。
     *
     * 超过这个行数后，输入框高度停在这里、文字在框内自己上下滚动（见
     * [com.todo.ui.component.NeumorphTextField] 的 minLines / maxLines），面板高度不再随行数长高。
     * 取 4：三行时仍能一眼看全一条较长的待办，四行约 88dp，还没把面板撑到需要滚动。
     */
    const val TODO_CONTENT_MAX_LINES = 4
}
