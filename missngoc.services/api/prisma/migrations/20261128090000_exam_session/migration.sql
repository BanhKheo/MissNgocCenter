-- Bài kiểm tra gắn với một buổi học (không bắt buộc)
ALTER TABLE "exams" ADD COLUMN "session_id" UUID;

CREATE INDEX "exams_session_id_idx" ON "exams"("session_id");

ALTER TABLE "exams" ADD CONSTRAINT "exams_session_id_fkey" FOREIGN KEY ("session_id") REFERENCES "class_sessions"("id") ON DELETE SET NULL ON UPDATE CASCADE;
