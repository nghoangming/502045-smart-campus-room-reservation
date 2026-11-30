const hasVietnamese = /[\u00c0-\u024f\u1e00-\u1eff]/u;

export async function fetchWithUiNetworkError(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
  try {
    return await fetch(input, init);
  } catch {
    throw new Error("Không thể kết nối đến hệ thống. Vui lòng kiểm tra kết nối mạng và thử lại.");
  }
}

export function apiErrorMessage(status: number, message: string | null | undefined, path = "", method = "GET"): string {
  const raw = message?.trim() ?? "";
  const normalized = raw.toLowerCase();

  if (status === 429 && path === "/auth/login") return "Bạn đã nhập sai mật khẩu quá nhiều lần. Vui lòng thử lại sau 15 phút.";
  if (/starttime must be strictly before endtime|starttime must be earlier than endtime/.test(normalized)) {
    return "Thời gian bắt đầu phải trước thời gian kết thúc.";
  }
  if (/starttime must be in the future|cannot approve a reservation after its start time/.test(normalized)) {
    return "Thời điểm bắt đầu phải ở tương lai.";
  }
  if (/already booked|already has a booking|concurrent update detected|resource is currently busy/.test(normalized)) {
    return "Khung giờ này vừa được đặt hoặc đang có thay đổi. Vui lòng tải lại và chọn khung giờ khác.";
  }
  if (/room is not active/.test(normalized)) return "Phòng đã ngừng hoạt động. Vui lòng chọn phòng khác.";
  if (/room is not of type/.test(normalized)) return "Phòng không phù hợp với loại đặt phòng đã chọn.";
  if (/reservation \d+ is not active/.test(normalized)) return "Lịch đặt phòng này không còn hiệu lực.";
  if (/only pending reservations can be reviewed/.test(normalized)) return "Chỉ có thể xử lý yêu cầu đang chờ duyệt.";
  if (/seat is not available|seat is already reserved|seat must be available/.test(normalized)) {
    return "Ghế này không còn trống. Vui lòng chọn ghế khác.";
  }
  if (/class booking must be approved/.test(normalized)) {
    return "Buổi học chưa được duyệt nên chưa thể đặt ghế.";
  }
  if (/check-in opens/.test(normalized)) {
    return "Chỉ có thể điểm danh từ phút thứ 5 đến trước phút thứ 20 của buổi học.";
  }
  if (/not your class session/.test(normalized)) {
    return "Bạn chỉ có thể thao tác với buổi học do mình phụ trách.";
  }

  // Keep messages that the API already returned in Vietnamese.
  if (raw && hasVietnamese.test(raw)) return raw;

  if (path === "/auth/login") return "Email hoặc mật khẩu chưa đúng. Vui lòng kiểm tra lại.";
  if (path.startsWith("/auth/activate") || path.startsWith("/auth/reset-password") || path.startsWith("/auth/verify-personal-email")) {
    return "Liên kết không hợp lệ hoặc đã hết hạn. Vui lòng yêu cầu liên kết mới.";
  }

  if (status === 400) {
    if (/starttime|endtime|date|time/.test(normalized)) {
      return "Thời gian chưa hợp lệ. Vui lòng kiểm tra ngày, giờ bắt đầu và giờ kết thúc.";
    }
    return "Thông tin chưa hợp lệ. Vui lòng kiểm tra lại.";
  }
  if (status === 401) return "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";
  if (status === 403) return "Bạn không có quyền thực hiện thao tác này.";
  if (status === 404) return "Không tìm thấy thông tin bạn yêu cầu.";
  if (status === 409) {
    if (path.includes("seat-reservations")) return "Ghế này hoặc buổi học vừa được người khác đặt. Vui lòng tải lại sơ đồ ghế.";
    if (path.includes("reservations")) return "Khung giờ này không còn trống. Vui lòng tải lại và chọn khung giờ khác.";
    if (method === "DELETE" && path.startsWith("/rooms/")) return "Phòng đã có lịch đặt hoặc báo cáo sự cố nên không thể xóa. Hãy chuyển phòng sang trạng thái bảo trì.";
    if (method === "DELETE" && path.startsWith("/resources/")) return "Thiết bị đã có báo cáo sự cố nên không thể xóa. Hãy chuyển sang trạng thái bảo trì.";
    return "Dữ liệu vừa thay đổi. Vui lòng tải lại rồi thử lại.";
  }
  if (status === 429) return "Bạn thao tác quá nhanh. Vui lòng chờ một chút rồi thử lại.";
  if (status >= 500) return "Hệ thống đang gặp sự cố. Vui lòng thử lại sau.";
  return "Không thể hoàn tất yêu cầu. Vui lòng thử lại.";
}
