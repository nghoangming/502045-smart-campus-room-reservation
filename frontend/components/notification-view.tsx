"use client";

import { useState } from "react";
import useSWR from "swr";
import { ArrowRight, Check, RefreshCw } from "lucide-react";
import { campusApi } from "@/lib/campus-api";
import type { ApiNotification } from "@/lib/campus-api";
import { viDate, viTime } from "@/lib/workspace-types";

function notificationCopy(item: ApiNotification) {
  if (item.type === "BOOKING") {
    const status = item.message.match(/\b(CONFIRMED|REJECTED|CANCELLED|PENDING)\b/)?.[1];
    if (status) {
      const copy: Record<string, string> = {
        CONFIRMED: "Yêu cầu đặt phòng của bạn đã được duyệt.",
        REJECTED: "Yêu cầu đặt phòng của bạn đã bị từ chối.",
        CANCELLED: "Lịch đặt phòng của bạn đã được hủy.",
        PENDING: "Yêu cầu đặt phòng của bạn đang chờ được xem xét.",
      };
      return { title: "Cập nhật yêu cầu đặt phòng", message: copy[status] };
    }
    return {
      title: item.title.replace(/\bAdmin\b/g, "Quản trị viên"),
      message: item.message.replace(/\bAdmin\b/g, "Quản trị viên"),
    };
  }
  if (item.type === "ABSENCE") {
    const status = item.message.match(/\b(APPROVED|REJECTED|CANCELLED|PENDING)\b/)?.[1];
    if (status) {
      const copy: Record<string, string> = {
        APPROVED: "Yêu cầu báo vắng của bạn đã được duyệt.",
        REJECTED: "Yêu cầu báo vắng của bạn đã bị từ chối.",
        CANCELLED: "Yêu cầu báo vắng của bạn đã được hủy.",
        PENDING: "Yêu cầu báo vắng của bạn đang chờ được xem xét.",
      };
      return { title: "Cập nhật yêu cầu báo vắng", message: copy[status] };
    }
    return {
      title: item.title.replace(/\bAdmin\b/g, "Quản trị viên"),
      message: item.message.replace(/\bAdmin\b/g, "Quản trị viên"),
    };
  }
  if (item.type !== "INCIDENT") return { title: item.title, message: item.message };
  const status = item.message.match(/\b(IN_PROGRESS|RESOLVED|REJECTED|OPEN)\b/)?.[1];
  const copy: Record<string, string> = {
    IN_PROGRESS: "Báo cáo sự cố của bạn đang được xử lý.",
    RESOLVED: "Báo cáo sự cố của bạn đã được xử lý.",
    REJECTED: "Báo cáo sự cố của bạn đã bị từ chối.",
    OPEN: "Báo cáo sự cố của bạn đã được tiếp nhận.",
  };
  return {
    title: "Cập nhật báo cáo sự cố",
    message: status ? copy[status] : "Báo cáo sự cố của bạn đã được cập nhật.",
  };
}

export function NotificationView({ accountId, onOpen }: { accountId: number; onOpen: (tab: string) => void }) {
  const { data = [], error, isLoading, mutate } = useSWR(`notifications-${accountId}`, campusApi.notifications, { refreshInterval: 10000, revalidateOnFocus: true });
  const [busyId, setBusyId] = useState<number | null>(null);
  const [actionError, setActionError] = useState("");
  const unreadCount = data.filter(item => !item.read).length;

  const markRead = async (id: number): Promise<boolean> => {
    setBusyId(id);
    setActionError("");
    try {
      await campusApi.markNotificationRead(id);
      await mutate();
      return true;
    } catch (cause) {
      setActionError(cause instanceof Error ? cause.message : "Không thể đánh dấu đã đọc.");
      return false;
    } finally {
      setBusyId(null);
    }
  };

  const openNotification = async (id: number, read: boolean, tab: string) => {
    if (!read && !await markRead(id)) return;
    onOpen(tab);
  };

  const markAllRead = async () => {
    setBusyId(-1);
    setActionError("");
    try {
      await campusApi.markAllNotificationsRead();
      await mutate();
    } catch (cause) {
      setActionError(cause instanceof Error ? cause.message : "Không thể đánh dấu đã đọc.");
    } finally {
      setBusyId(null);
    }
  };

  return <div id="ws-notification-popover" className="ws-notification-popover" role="region" aria-label="Thông báo của tôi">
    <div className="ws-notification-popover-head">
      <div><strong>Thông báo</strong><span>{unreadCount} chưa đọc · {data.length} thông báo</span></div>
      <button type="button" className="ws-notification-refresh" onClick={() => void mutate()} disabled={isLoading || busyId !== null} aria-label="Tải lại thông báo" title="Tải lại"><RefreshCw size={17} /></button>
    </div>
    {(error || actionError) && <p className="ws-notification-error" role="alert">{actionError || "Không tải được thông báo. Hãy thử tải lại."}</p>}
    {isLoading && <p className="ws-notification-empty" role="status">Đang tải thông báo...</p>}
    {!isLoading && !error && !data.length && <p className="ws-notification-empty">Bạn chưa có thông báo.</p>}
    {!isLoading && !error && !!data.length && <div className="ws-notification-scroll" role="list">
      {data.map(item => { const copy = notificationCopy(item); const targetTab = item.type === "INCIDENT" ? "incidents" : item.targetTab; return <article key={item.id} role="listitem" className={`ws-notification-row ${item.read ? "read" : "unread"}`}>
        <span className="ws-notification-dot" aria-hidden="true" />
        <div className="ws-notification-copy"><strong>{copy.title}</strong><p>{copy.message}</p><small>{viDate(item.createdAt)} · {viTime(item.createdAt)}</small>{targetTab && <button className="ws-notification-open" type="button" disabled={busyId !== null} onClick={() => void openNotification(item.id, item.read, targetTab)}>{targetTab === "incidents" ? "Xem sự cố" : "Xem báo vắng"} <ArrowRight size={14} /></button>}</div>
        {!item.read && <button className="ws-notification-mark" type="button" disabled={busyId !== null} onClick={() => void markRead(item.id)} aria-label={`Đánh dấu đã đọc: ${copy.title}`} title="Đánh dấu đã đọc"><Check size={15} /></button>}
      </article>; })}
    </div>}
    {!!unreadCount && <div className="ws-notification-popover-foot"><button type="button" onClick={() => void markAllRead()} disabled={isLoading || !!error || busyId !== null}>{busyId === -1 ? "Đang cập nhật..." : "Đánh dấu tất cả đã đọc"}</button></div>}
  </div>;
}
