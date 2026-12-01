import { BookOutlined, CodeOutlined, DownOutlined, EditOutlined, FileExcelOutlined, SettingOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { App, Button, Card, Descriptions, Dropdown, Tabs, Tag } from 'antd';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { GRADING_MODE_LABEL, PMS, RoutePaths } from '@missngoc/core';
import { downloadBlob, errorMessage, patch, saveBlob } from '../../api/client';
import { qk, useAnswerKeys, useExam, useSubmissions } from '../../api/queries';
import type { AnswerKeyGrid } from '../../api/types';
import { VIEW_REPORT } from '../../auth/permissions';
import { ImportExcelButton } from '../../components/buttons';
import { ImportModal } from '../../components/ImportModal';
import { QueryError } from '../../components/LoadError';
import { PageHeader } from '../../components/PageHeader';
import { SparkIcon } from '../../components/SparkIcon';
import { useCan } from '../../store';
import { formatDate } from '../../utils/format';
import { AiAnswerModal } from './AiAnswerModal';
import { AnswerKeyPanel } from './AnswerKeyPanel';
import { ExamFormModal } from './ExamFormModal';
import { KeyPreview } from './KeyPreview';
import { keyStatus } from './keyStatus';
import { QuestionStats } from './QuestionStats';
import { SubmissionsTab } from './SubmissionsTab';

export function ExamDetailPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const { message } = App.useApp();
  const queryClient = useQueryClient();
  const canExam = useCan(PMS.EXAM_AD);
  const canGrade = useCan(PMS.GRD_USER);
  const canAtt = useCan(PMS.ATT_USER);
  const canReport = useCan(...VIEW_REPORT);
  const exam = useExam(id);
  const keys = useAnswerKeys(id, canExam || canGrade);
  const subs = useSubmissions(id);
  const [tab, setTab] = useState('subs');
  const [importKeys, setImportKeys] = useState(false);
  const [aiAnswer, setAiAnswer] = useState(false);
  const [editExam, setEditExam] = useState(false);
  const [exporting, setExporting] = useState(false);

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: qk.exam(id) });
    void queryClient.invalidateQueries({ queryKey: qk.answerKeys(id) });
    void queryClient.invalidateQueries({ queryKey: qk.submissions(id) });
    void queryClient.invalidateQueries({ queryKey: qk.report(id) });
    void queryClient.invalidateQueries({ queryKey: qk.stats(id) });
  };

  const toggleArchive = async () => {
    try {
      await patch(`/exams/${id}`, { status: e?.status === 'ARCHIVED' ? 'OPEN' : 'ARCHIVED' });
      refresh();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const exportXlsx = async () => {
    setExporting(true);
    try {
      const { blob, fileName } = await downloadBlob(`/exams/${id}/report?format=xlsx`);
      saveBlob(blob, fileName ?? 'bang-diem.xlsx');
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setExporting(false);
    }
  };

  const e = exam.data;
  if (exam.isLoadingError) return <QueryError query={[exam, subs]} what="bài kiểm tra" />;
  if (!e) return <Card loading />;
  const manual = e.gradingMode === 'MANUAL';
  // Bài nhập điểm tay: giáo viên có quyền điểm danh cũng sửa được
  const canEditExam = canExam || (manual && canAtt);
  const gradedTotal = `${e.counts.GRADED}/${e.counts.total}`;

  // Bài nhập điểm tay không có đáp án: chỉ hiện thông tin bài
  const infoTab = (
    <Descriptions size="small" column={1}>
      <Descriptions.Item label="Cách chấm">{GRADING_MODE_LABEL[e.gradingMode]}</Descriptions.Item>
      <Descriptions.Item label="Thang điểm">{e.maxScore}</Descriptions.Item>
      {!manual && <Descriptions.Item label="Đáp án">{keyStatus(e)}</Descriptions.Item>}
    </Descriptions>
  );

  const answersTab = keys.data ? (
    <AnswerKeyPanel
      exam={e}
      keys={keys.data}
      canEdit={canExam}
      onSaved={refresh}
      actions={
        <>
          <Button icon={<SparkIcon />} onClick={() => setAiAnswer(true)}>
            Soạn đáp án bằng AI
          </Button>
          <ImportExcelButton onClick={() => setImportKeys(true)} />
          <Button icon={<CodeOutlined />} onClick={() => navigate(RoutePaths.examDsl(id))}>
            Soạn bằng ExamDSL
          </Button>
        </>
      }
    />
  ) : (
    <Card loading variant="borderless" />
  );

  const submissionsTab = <SubmissionsTab exam={e} rows={subs.data ?? []} loading={subs.isLoading} onChanged={refresh} />;

  const items = manual
    ? [
        { key: 'subs', label: 'Điểm', children: submissionsTab },
        { key: 'info', label: 'Thông tin', children: infoTab },
      ]
    : [
        { key: 'subs', label: `Bài làm (${gradedTotal})`, children: submissionsTab },
        { key: 'keys', label: 'Đáp án', children: answersTab },
        { key: 'stats', label: 'Thống kê câu sai', children: <QuestionStats examId={id} enabled={tab === 'stats'} /> },
      ];

  return (
    <div>
      <QueryError query={[exam, subs]} what="bài kiểm tra" />
      <PageHeader
        parents={[
          { label: 'Quản lý lớp học', to: RoutePaths.classes },
          { label: e.class.name, to: RoutePaths.classDetail(e.class.id) },
        ]}
        back={{ label: e.title, to: RoutePaths.classDetail(e.class.id) }}
        title={manual ? 'Nhập điểm' : 'Chấm bằng ảnh'}
        tags={e.status === 'ARCHIVED' && <Tag>Đã lưu trữ</Tag>}
        subtitle={
          <>
            {[
              e.title,
              `Ngày kiểm tra ${formatDate(e.examDate)}`,
              `Điểm tối đa ${e.maxScore}`,
              `Trọng số ${e.effectiveWeight}${e.category ? ` (${e.category.name})` : ''}`,
            ].join(' · ')}
            {e.session && (
              <>
                {' · '}
                <Link to={RoutePaths.classSession(e.class.id, e.session.id)}>Buổi học {formatDate(e.session.date)}</Link>
              </>
            )}
          </>
        }
        actions={
          <>
            {canReport && !manual && (
              <Button type="text" icon={<FileExcelOutlined />} loading={exporting} onClick={exportXlsx}>
                Xuất Excel
              </Button>
            )}
            {canEditExam && (
              <Dropdown
                trigger={['click']}
                menu={{
                  items: [
                    { key: 'edit', icon: <EditOutlined />, label: 'Sửa thông tin bài' },
                    ...(canReport ? [{ key: 'report', icon: <BookOutlined />, label: 'Mở bảng điểm' }] : []),
                    { key: 'archive', label: e.status === 'ARCHIVED' ? 'Mở lại bài' : 'Lưu trữ bài' },
                  ],
                  onClick: ({ key }) => {
                    if (key === 'edit') setEditExam(true);
                    else if (key === 'report') navigate(RoutePaths.examReport(id));
                    else void toggleArchive();
                  },
                }}
              >
                <Button type="text" icon={<SettingOutlined />}>
                  Cài đặt <DownOutlined style={{ fontSize: 10 }} />
                </Button>
              </Dropdown>
            )}
          </>
        }
      />

      <Card>
        <Tabs activeKey={tab} onChange={setTab} items={items} />
      </Card>

      <AiAnswerModal open={aiAnswer} exam={e} onClose={() => setAiAnswer(false)} onSaved={refresh} />
      <ImportModal<AnswerKeyGrid[]>
        open={importKeys}
        onClose={() => setImportKeys(false)}
        type="answer-keys"
        specParams={{ examId: id }}
        uploadUrl={`/exams/${id}/answer-keys/import`}
        onSaved={refresh}
        renderExtra={(grid) => (grid.length ? <KeyPreview keys={grid} /> : null)}
      />
      <ExamFormModal open={editExam} value={e} onClose={() => setEditExam(false)} onSaved={refresh} />
    </div>
  );
}
