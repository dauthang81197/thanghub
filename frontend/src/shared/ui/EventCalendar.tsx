import { EventCalendar as MuiEventCalendar, type EventCalendarProps as MuiProps } from "@mui/x-scheduler/event-calendar";
import type { SchedulerEvent as MuiEvent } from "@mui/x-scheduler/models";
import { useIsPhone } from "../hooks/useIsPhone";

type Mode = "day" | "week" | "month" | "agenda";
export type SchedulerEvent = MuiEvent;
export type EventCalendarProps = MuiProps<MuiEvent, object>;

const UNIT: Record<Mode, string> = { day: "ngày", week: "tuần", month: "tháng", agenda: "danh sách" };

/** The words of the scheduler that this app can show; its own Vietnamese pack is still empty. */
const localeText = {
  editEvent: "Mở",
  showEventDetails: "Xem chi tiết",
  editEventButtonAriaLabel: "Mở việc này",
  eventContextMenuAriaLabel: "Thao tác",
  eventActionsToolbarAriaLabel: "Thao tác",
  closeButtonLabel: "Đóng",
  closeButtonAriaLabel: "Đóng",
  cancel: "Hủy",
  somethingWentWrongError: "Có lỗi, hãy thử lại.",
  agenda: "Danh sách",
  day: "Ngày",
  month: "Tháng",
  week: "Tuần",
  today: "Hôm nay",
  viewSwitcherAriaLabel: "Kiểu xem",
  closeSidePanel: "Đóng khung bên",
  openSidePanel: "Mở khung bên",
  openMenu: "Mở menu",
  preferencesMenu: "Tùy chọn",
  allDay: "Cả ngày",
  dayGridLabel: "Việc cả ngày",
  hiddenEvents: (count: number) => `+${count} việc nữa`,
  nextTimeSpan: (view: Mode) => `${UNIT[view]} sau`,
  previousTimeSpan: (view: Mode) => `${UNIT[view]} trước`,
  agendaViewEmptyStateLabel: "Chưa có việc nào",
  miniCalendarLabel: "Lịch nhỏ",
  miniCalendarGoToPreviousMonth: "Tháng trước trong lịch nhỏ",
  miniCalendarGoToNextMonth: "Tháng sau trong lịch nhỏ",
  calendarContentAriaLabel: "Nội dung lịch",
  eventAriaLabelTimeRange: (start: string, end: string) => `${start} đến ${end}`,
  eventAriaLabelDateRange: (start: string, end: string) => `Từ ${start} đến ${end}`,
  eventAriaLabelAllDay: "Cả ngày",
};

/** A phone's month cells are too narrow for the words. */
const phoneLocaleText = { ...localeText, hiddenEvents: (count: number) => `+${count}` };

/**
 * MUI's event calendar, speaking Vietnamese with a 24-hour clock and weeks from Monday. Not part of the
 * index of the UI parts: it is large, and only a page that loads it on demand should carry it.
 */
export function EventCalendar(props: EventCalendarProps) {
  const phone = useIsPhone();
  return (
    <MuiEventCalendar
      dateLocale="vi-VN"
      localeText={phone ? phoneLocaleText : localeText}
      defaultPreferences={{ ampm: false, weekStartsOn: 1, isSidePanelOpen: false }}
      preferencesMenuConfig={false}
      {...props}
    />
  );
}
