package com.wild0408.nanxinshiguang.service.notification

/**
 * 全应用通知 ID 与 PendingIntent / AlarmManager requestCode 统一分区表。
 *
 * 所有通知与闹钟都从此对象获取 ID，避免跨模块撞号导致通知被覆写或闹钟被误取消。
 */
object NotificationIds {
    /** 当前活跃课程提醒通知 ID（首弹、分钟刷新、下课取消、关闭按钮均操作此单一 ID） */
    const val COURSE_ACTIVE = 50001

    /** 校园公告订阅通知 ID（单条或 Inbox 汇总） */
    const val BULLETIN_SUMMARY = 61024

    /** 每日静默同步检测到课表/考试/成绩变动通知 ID */
    const val ACADEMIC_CHANGE = 61030

    /** 7MA 骑行中实时常驻通知 ID */
    const val SEVENMA_RIDING_ACTIVE = 62050

    // --- AlarmManager 闹钟槽位 ---
    /** 上课自动静音/勿扰：开启闹钟 */
    const val ALARM_DND_START = 50001

    /** 上课自动静音/勿扰：关闭闹钟 */
    const val ALARM_DND_END = 50002

    /** 课程提醒槽位起始 ID（共 101 个槽位：50010..50110） */
    const val ALARM_COURSE_SLOT_START = 50010
    const val ALARM_COURSE_SLOT_COUNT = 101
    const val ALARM_COURSE_SLOT_END = ALARM_COURSE_SLOT_START + ALARM_COURSE_SLOT_COUNT - 1

    /** 课程通知：下课自动取消闹钟 */
    const val ALARM_COURSE_CANCEL = 59001

    /** 课程通知：Live Update 定时刷新闹钟 */
    const val ALARM_COURSE_REFRESH = 59002

    /** 桌面小组件：跨日零点保活刷新闹钟（防止国产 ROM 夜间冻结导致早起停在昨天） */
    const val ALARM_WIDGET_MIDNIGHT = 59010

    /** 校园公告订阅：后台定时唤醒兜底闹钟（防止 ColorOS 等国产 ROM 冻结 WorkManager） */
    const val ALARM_BULLETIN_WAKEUP = 59011

    // --- PendingIntent requestCode ---
    /** 课程通知「关闭」按钮广播 */
    const val PI_COURSE_DISMISS = 59003

    /** 课程通知点击打开主界面 */
    const val PI_COURSE_CONTENT = 59004

    /** 公告通知点击打开详情/列表 */
    const val PI_BULLETIN_CONTENT = 61024

    /** 7MA 骑行通知点击打开控车页 / 快捷控车按钮 */
    const val PI_SEVENMA_CONTENT = 62051
    const val PI_SEVENMA_TEMP_LOCK = 62052
    const val PI_SEVENMA_RING = 62053
}
