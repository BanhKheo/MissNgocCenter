-- AlterTable
ALTER TABLE "classes" ADD COLUMN     "code" TEXT,
ADD COLUMN     "schedule_days" INTEGER[] DEFAULT ARRAY[]::INTEGER[],
ADD COLUMN     "schedule_end" TEXT,
ADD COLUMN     "schedule_start" TEXT;

-- CreateIndex
CREATE UNIQUE INDEX "classes_code_key" ON "classes"("code");

