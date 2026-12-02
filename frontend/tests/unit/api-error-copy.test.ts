import assert from "node:assert/strict";
import test from "node:test";
import { apiErrorMessage } from "../../lib/api-error-copy";

test("translates past-time validation errors into Vietnamese", () => {
  assert.equal(
    apiErrorMessage(400, "startTime must be in the future", "/study-room-reservations", "POST"),
    "Thời điểm bắt đầu phải ở tương lai.",
  );
});

test("preserves an API error that is already written in Vietnamese", () => {
  assert.equal(
    apiErrorMessage(400, "Thời gian bắt đầu phải trước thời gian kết thúc."),
    "Thời gian bắt đầu phải trước thời gian kết thúc.",
  );
});

test("gives a seat-specific conflict message", () => {
  assert.equal(
    apiErrorMessage(409, "duplicate seat", "/seat-reservations/hold", "POST"),
    "Ghế này hoặc buổi học vừa được người khác đặt. Vui lòng tải lại sơ đồ ghế.",
  );
});

test("explains login lockout separately from generic rate limiting", () => {
  assert.equal(
    apiErrorMessage(429, "Too many attempts", "/auth/login", "POST"),
    "Bạn đã nhập sai mật khẩu quá nhiều lần. Vui lòng thử lại sau 15 phút.",
  );
  assert.equal(
    apiErrorMessage(429, "Too many requests", "/rooms", "GET"),
    "Bạn thao tác quá nhanh. Vui lòng chờ một chút rồi thử lại.",
  );
});

test("uses a safe Vietnamese fallback for unexpected server errors", () => {
  assert.equal(
    apiErrorMessage(503, "Service Unavailable"),
    "Hệ thống đang gặp sự cố. Vui lòng thử lại sau.",
  );
});
