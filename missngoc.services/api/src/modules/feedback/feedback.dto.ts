import { ApiProperty, ApiPropertyOptional } from '@nestjs/swagger';
import { Transform } from 'class-transformer';
import { IsEnum, IsIn, IsOptional, IsString, MaxLength, MinLength } from 'class-validator';
import { PageQueryDto } from '../../common/pagination';

export const FEEDBACK_TYPES = ['BUG', 'SUGGESTION'] as const;
export const FEEDBACK_STATUSES = ['NEW', 'IN_PROGRESS', 'DONE', 'REJECTED'] as const;
export type FeedbackTypeName = (typeof FEEDBACK_TYPES)[number];
export type FeedbackStatusName = (typeof FEEDBACK_STATUSES)[number];

const trim = ({ value }: { value: unknown }) => (typeof value === 'string' ? value.trim() : value);

export class FeedbackCreateRequestDto {
  @ApiProperty({ enum: FEEDBACK_TYPES })
  @IsIn(FEEDBACK_TYPES)
  type: FeedbackTypeName;

  @ApiProperty({ example: 'Thêm nút Sửa cho bài kiểm tra' })
  @Transform(trim)
  @IsString()
  @MinLength(3, { message: 'Tiêu đề tối thiểu 3 ký tự' })
  @MaxLength(200)
  title: string;

  @ApiProperty()
  @Transform(trim)
  @IsString()
  @MinLength(5, { message: 'Nội dung tối thiểu 5 ký tự' })
  @MaxLength(5000)
  content: string;
}

export class FeedbackReplyRequestDto {
  @ApiProperty()
  @Transform(trim)
  @IsString()
  @MinLength(1)
  @MaxLength(5000)
  content: string;
}

export class FeedbackStatusRequestDto {
  @ApiProperty({ enum: FEEDBACK_STATUSES })
  @IsEnum(FEEDBACK_STATUSES)
  status: FeedbackStatusName;
}

export class FeedbackFilterRequestDto extends PageQueryDto {
  @ApiPropertyOptional({ enum: ['mine', 'all'], default: 'mine', description: 'mine = góp ý của tôi; all = cả trung tâm' })
  @IsOptional()
  @IsIn(['mine', 'all'])
  scope: 'mine' | 'all' = 'mine';

  @ApiPropertyOptional({ enum: FEEDBACK_STATUSES })
  @IsOptional()
  @IsIn(FEEDBACK_STATUSES)
  status?: FeedbackStatusName;

  @ApiPropertyOptional({ enum: FEEDBACK_TYPES })
  @IsOptional()
  @IsIn(FEEDBACK_TYPES)
  type?: FeedbackTypeName;
}
