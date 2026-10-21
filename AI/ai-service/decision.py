"""Logic chốt: chỉ công nhận một món khi nó vượt ngưỡng ở nhiều lần đoán liên tiếp.

- Lọc nhiễu thoáng qua (tay đưa qua, camera rung).
- Món bị nhấc ra (nhiều lần liền dưới ngưỡng) -> reset, chờ món mới.
- Đổi sang món khác mà không nhấc ra -> món mới đủ số lần sẽ thay món cũ.
"""
from dataclasses import dataclass


@dataclass
class Decision:
    confirmed: str | None  # món đã chốt, None = chưa chốt
    streak: int            # số lần liên tiếp món hiện tại vượt ngưỡng
    just_confirmed: bool   # True đúng 1 lần, ngay lúc vừa chốt (sau này: gửi sang backend Go)


class DecisionMaker:
    def __init__(self, threshold, confirm_frames, reset_frames):
        self.threshold = threshold
        self.confirm_frames = confirm_frames
        self.reset_frames = reset_frames
        self.confirmed = None
        self.candidate = None
        self.streak = 0
        self.low_streak = 0

    def update(self, label, conf):
        just_confirmed = False
        if conf >= self.threshold:
            self.low_streak = 0
            self.streak = self.streak + 1 if label == self.candidate else 1
            self.candidate = label
            if self.streak >= self.confirm_frames and label != self.confirmed:
                self.confirmed = label
                just_confirmed = True
        else:
            self.candidate, self.streak = None, 0
            self.low_streak += 1
            if self.low_streak >= self.reset_frames:
                self.confirmed = None
        return Decision(self.confirmed, self.streak, just_confirmed)
