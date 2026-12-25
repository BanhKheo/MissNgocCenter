import { Module } from '@nestjs/common';
import { GradingModule } from '../grading/grading.module';
import { AiAnswerController } from './ai-answer/ai-answer.controller';
import { AiAnswerService } from './ai-answer/ai-answer.service';
import { ExamsController } from './controllers/exams.controller';
import { AnswerKeysService } from './services/answer-keys.service';
import { ExamsService } from './services/exams.service';

@Module({
  imports: [GradingModule],
  controllers: [ExamsController, AiAnswerController],
  providers: [ExamsService, AnswerKeysService, AiAnswerService],
  exports: [ExamsService],
})
export class ExamsModule {}
