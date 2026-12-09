<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import {
  advancedApi,
  AwardApplicationItem,
  AwardApplicationPayload,
  AwardPublicityItem,
  AwardRuleItem,
} from '../api/advanced';
import { useAuthStore } from '../stores/auth';

const auth = useAuthStore();
const tab = ref('applications');
const applications = ref<AwardApplicationItem[]>([]);
const rules = ref<AwardRuleItem[]>([]);
const publicity = ref<AwardPublicityItem[]>([]);
const loading = ref(false);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');
const applicationModalOpen = ref(false);
const reviewModalOpen = ref(false);
const ruleModalOpen = ref(false);
const publicityModalOpen = ref(false);
const submitting = ref(false);
const targetApplication = ref<AwardApplicationItem | null>(null);
const targetRule = ref<AwardRuleItem | null>(null);

const role = computed(() => auth.user?.primaryRole ?? '');
const canApply = computed(() => ['STUDENT', 'TEACHER', 'SCHOOL_ADMIN'].includes(role.value));
const canReview = computed(() => role.value === 'COLLEGE_ADMIN' || role.value === 'SCHOOL_ADMIN');
const canManage = computed(() => role.value === 'SCHOOL_ADMIN');

const applicationForm = reactive({
  awardType: 'EXCELLENT_STUDENT',
  applicantId: null as number | null,
  batchId: null as number | null,
  reason: '',
  teacherComment: '',
});

const reviewForm = ref({
  decision: 'APPROVED' as 'APPROVED' | 'RETURNED' | 'REJECTED',
  rank: 1,
  comment: '',
});

const ruleForm = reactive({
  batchId: null as number | null,
  awardType: 'EXCELLENT_STUDENT',
  conditionJson: '{"minTotalScore":80}',
  quotaJson: '{"quota":10}',
  publicityDays: 5,
  status: 'ACTIVE',
});

const publicityForm = reactive({
  batchId: null as number | null,
  publicityType: 'AWARD_PUBLICITY',
  title: '',
  content: '',
  startAt: '',
  endAt: '',
});

async function load() {
  loading.value = true;
  try {
    const applicationPage = await advancedApi.listAwardApplications(1, 200);
    applications.value = applicationPage.items;
    if (canManage.value) {
      const [ruleList, publicityList] = await Promise.all([
        advancedApi.listAwardRules(),
        advancedApi.listAwardPublicity(),
      ]);
      rules.value = ruleList;
      publicity.value = publicityList;
    }
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '加载评优数据失败';
  } finally {
    loading.value = false;
  }
}

function openApplication() {
  const first = applications.value[0];
  applicationForm.applicantId = first?.applicantId ?? null;
  applicationForm.batchId = first?.batchId ?? null;
  applicationForm.reason = '';
  applicationForm.teacherComment = '';
  applicationModalOpen.value = true;
}

function openReview(item: AwardApplicationItem) {
  targetApplication.value = item;
  reviewForm.value = { decision: 'APPROVED', rank: 1, comment: '' };
  reviewModalOpen.value = true;
}

function openRule(item?: AwardRuleItem) {
  targetRule.value = item ?? null;
  ruleForm.batchId = item?.batchId ?? null;
  ruleForm.awardType = item?.awardType ?? 'EXCELLENT_STUDENT';
  ruleForm.conditionJson = item?.conditionJson ?? '{"minTotalScore":80}';
  ruleForm.quotaJson = item?.quotaJson ?? '{"quota":10}';
  ruleForm.publicityDays = item?.publicityDays ?? 5;
  ruleForm.status = item?.status ?? 'ACTIVE';
  ruleModalOpen.value = true;
}

function openPublicity() {
  publicityForm.title = '';
  publicityForm.content = '';
  publicityForm.startAt = '';
  publicityForm.endAt = '';
  publicityModalOpen.value = true;
}

async function submitApplication() {
  if (applicationForm.applicantId == null || applicationForm.batchId == null) {
    messageType.value = 'error';
    message.value = '请选择申请人和批次';
    return;
  }
  submitting.value = true;
  try {
    const payload: AwardApplicationPayload = {
      awardType: applicationForm.awardType,
      applicantId: applicationForm.applicantId,
      batchId: applicationForm.batchId,
      reason: applicationForm.reason,
      teacherComment: applicationForm.teacherComment || null,
    };
    await advancedApi.createAwardApplication(payload);
    applicationModalOpen.value = false;
    messageType.value = 'success';
    message.value = '评优申请已提交';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '提交评优申请失败';
  } finally {
    submitting.value = false;
  }
}

async function submitReview() {
  if (!targetApplication.value) return;
  submitting.value = true;
  try {
    await advancedApi.reviewAward(
      targetApplication.value.id,
      role.value === 'COLLEGE_ADMIN' ? 'college' : 'school',
      {
        decision: reviewForm.value.decision,
        rank: role.value === 'COLLEGE_ADMIN' ? reviewForm.value.rank : null,
        comment: reviewForm.value.comment,
      },
    );
    reviewModalOpen.value = false;
    messageType.value = 'success';
    message.value = '评优复核已提交';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '评优复核失败';
  } finally {
    submitting.value = false;
  }
}

async function submitRule() {
  if (ruleForm.batchId == null) {
    messageType.value = 'error';
    message.value = '请选择批次';
    return;
  }
  submitting.value = true;
  try {
    const payload = {
      batchId: ruleForm.batchId,
      awardType: ruleForm.awardType,
      conditionJson: ruleForm.conditionJson,
      quotaJson: ruleForm.quotaJson,
      publicityDays: Number(ruleForm.publicityDays),
      status: ruleForm.status,
    };
    if (targetRule.value) {
      await advancedApi.updateAwardRule(targetRule.value.id, payload);
    } else {
      await advancedApi.createAwardRule(payload);
    }
    ruleModalOpen.value = false;
    messageType.value = 'success';
    message.value = targetRule.value ? '评优规则已更新' : '评优规则已创建';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '保存评优规则失败';
  } finally {
    submitting.value = false;
  }
}

async function submitPublicity() {
  if (publicityForm.batchId == null || !publicityForm.startAt || !publicityForm.endAt) {
    messageType.value = 'error';
    message.value = '请填写批次和公示时间';
    return;
  }
  submitting.value = true;
  try {
    await advancedApi.createAwardPublicity({
      batchId: publicityForm.batchId,
      publicityType: publicityForm.publicityType,
      title: publicityForm.title,
      content: publicityForm.content,
      startAt: `${publicityForm.startAt}:00`,
      endAt: `${publicityForm.endAt}:00`,
    });
    publicityModalOpen.value = false;
    messageType.value = 'success';
    message.value = '评优公示已创建';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '创建评优公示失败';
  } finally {
    submitting.value = false;
  }
}

async function publishPublicity(item: AwardPublicityItem) {
  submitting.value = true;
  try {
    await advancedApi.publishAwardPublicity(item.id);
    messageType.value = 'success';
    message.value = '评优公示已发布';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '发布评优公示失败';
  } finally {
    submitting.value = false;
  }
}

onMounted(load);
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">优秀评选</h1>
        <p class="page-subtitle">申报、推荐、学院复核、学校确认、公示和异议处理。</p>
      </div>
      <div class="toolbar-actions">
        <a-button v-if="canApply" type="primary" @click="openApplication">提交评优申请</a-button>
        <a-button v-if="canManage" @click="openRule()">新建评优规则</a-button>
        <a-button v-if="canManage" @click="openPublicity">新建公示</a-button>
      </div>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <a-tabs v-model:activeKey="tab">
      <a-tab-pane key="applications" tab="评优申请">
        <div class="content-card">
          <a-table
            :columns="[
              { title: '申请人', dataIndex: 'applicantName', width: 120 },
              { title: '类型', dataIndex: 'awardType', width: 170 },
              { title: '批次', dataIndex: 'batchCode', width: 130 },
              { title: '申请理由', dataIndex: 'reason', width: 260 },
              { title: '学院状态', dataIndex: 'collegeStatus', width: 110 },
              { title: '学校状态', dataIndex: 'schoolStatus', width: 110 },
              { title: '公示', dataIndex: 'publicityStatus', width: 120 },
              { title: '最终状态', dataIndex: 'finalStatus', width: 110 },
              { title: '操作', key: 'action', width: 120 },
            ]"
            :data-source="applications"
            :loading="loading"
            row-key="id"
            :pagination="false"
            scroll-x="1300"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'action'">
                <a-button
                  v-if="canReview && record.finalStatus === 'PENDING'"
                  type="link"
                  size="small"
                  @click="openReview(record as AwardApplicationItem)"
                >
                  复核
                </a-button>
                <span v-else class="page-subtitle">已处理</span>
              </template>
              <template v-else-if="['collegeStatus', 'schoolStatus'].includes(String(column.dataIndex))">
                <a-tag :color="record[column.dataIndex] === 'APPROVED' ? 'green' : record[column.dataIndex] === 'RETURNED' || record[column.dataIndex] === 'REJECTED' ? 'red' : 'orange'">
                  {{ record[column.dataIndex] }}
                </a-tag>
              </template>
              <template v-else-if="column.dataIndex === 'finalStatus'">
                <a-tag :color="record.finalStatus === 'SELECTED' ? 'green' : record.finalStatus === 'REJECTED' ? 'red' : 'default'">
                  {{ record.finalStatus }}
                </a-tag>
              </template>
            </template>
          </a-table>
          <a-empty v-if="!loading && !applications.length" description="暂无评优申请" />
        </div>
      </a-tab-pane>

      <a-tab-pane v-if="canManage" key="rules" tab="评优规则">
        <div class="content-card">
          <a-table
            :columns="[
              { title: '批次', dataIndex: 'batchCode', width: 130 },
              { title: '评优类型', dataIndex: 'awardType', width: 180 },
              { title: '资格条件', dataIndex: 'conditionJson', width: 220 },
              { title: '名额', dataIndex: 'quotaJson', width: 160 },
              { title: '公示天数', dataIndex: 'publicityDays', width: 100 },
              { title: '状态', dataIndex: 'status', width: 90 },
              { title: '操作', key: 'action', width: 90 },
            ]"
            :data-source="rules"
            :loading="loading"
            row-key="id"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'action'">
                <a-button type="link" size="small" @click="openRule(record as AwardRuleItem)">编辑</a-button>
              </template>
            </template>
          </a-table>
          <a-empty v-if="!loading && !rules.length" description="暂无评优规则" />
        </div>
      </a-tab-pane>

      <a-tab-pane v-if="canManage" key="publicity" tab="评优公示">
        <div class="content-card">
          <a-table
            :columns="[
              { title: '批次', dataIndex: 'batchCode', width: 130 },
              { title: '公示类型', dataIndex: 'publicityType', width: 150 },
              { title: '标题', dataIndex: 'title', width: 220 },
              { title: '开始时间', dataIndex: 'startAt', width: 170 },
              { title: '结束时间', dataIndex: 'endAt', width: 170 },
              { title: '状态', dataIndex: 'status', width: 110 },
              { title: '操作', key: 'action', width: 110 },
            ]"
            :data-source="publicity"
            :loading="loading"
            row-key="id"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'action'">
                <a-button
                  v-if="record.status !== 'PUBLISHED'"
                  type="link"
                  size="small"
                  :loading="submitting"
                  @click="publishPublicity(record as AwardPublicityItem)"
                >
                  发布
                </a-button>
                <span v-else class="page-subtitle">已发布</span>
              </template>
            </template>
          </a-table>
          <a-empty v-if="!loading && !publicity.length" description="暂无评优公示" />
        </div>
      </a-tab-pane>
    </a-tabs>

    <a-modal v-model:open="applicationModalOpen" title="提交评优申请" :confirm-loading="submitting" ok-text="提交申请" @ok="submitApplication">
      <a-form layout="vertical">
        <div class="form-grid">
          <a-form-item label="评优类型" required>
            <a-select v-model:value="applicationForm.awardType">
              <a-select-option value="EXCELLENT_STUDENT">优秀实习生</a-select-option>
              <a-select-option value="EXCELLENT_TEACHER">优秀指导教师</a-select-option>
            </a-select>
          </a-form-item>
          <a-form-item label="申请人 ID" required>
            <a-input-number v-model:value="applicationForm.applicantId" :min="1" style="width: 100%" />
          </a-form-item>
          <a-form-item label="批次 ID" required>
            <a-input-number v-model:value="applicationForm.batchId" :min="1" style="width: 100%" />
          </a-form-item>
        </div>
        <a-form-item label="申请理由" required>
          <a-textarea v-model:value="applicationForm.reason" :rows="4" />
        </a-form-item>
        <a-form-item label="教师推荐意见">
          <a-textarea v-model:value="applicationForm.teacherComment" :rows="3" />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal v-model:open="reviewModalOpen" title="评优复核" :confirm-loading="submitting" ok-text="提交复核" @ok="submitReview">
      <a-form layout="vertical">
        <a-form-item label="复核结果" required>
          <a-radio-group v-model:value="reviewForm.decision">
            <a-radio value="APPROVED">通过</a-radio>
            <a-radio value="RETURNED">退回</a-radio>
            <a-radio value="REJECTED">否决</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item v-if="role === 'COLLEGE_ADMIN'" label="学院排名">
          <a-input-number v-model:value="reviewForm.rank" :min="1" :max="999" />
        </a-form-item>
        <a-form-item label="复核意见">
          <a-textarea v-model:value="reviewForm.comment" :rows="4" />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal v-model:open="ruleModalOpen" :title="targetRule ? '编辑评优规则' : '新建评优规则'" :confirm-loading="submitting" ok-text="保存规则" @ok="submitRule">
      <a-form layout="vertical">
        <div class="form-grid">
          <a-form-item label="批次 ID" required>
            <a-input-number v-model:value="ruleForm.batchId" :min="1" style="width: 100%" />
          </a-form-item>
          <a-form-item label="评优类型" required>
            <a-input v-model:value="ruleForm.awardType" />
          </a-form-item>
          <a-form-item label="公示天数">
            <a-input-number v-model:value="ruleForm.publicityDays" :min="1" :max="90" />
          </a-form-item>
          <a-form-item label="状态">
            <a-select v-model:value="ruleForm.status">
              <a-select-option value="ACTIVE">启用</a-select-option>
              <a-select-option value="DISABLED">停用</a-select-option>
            </a-select>
          </a-form-item>
        </div>
        <a-form-item label="资格条件 JSON">
          <a-textarea v-model:value="ruleForm.conditionJson" :rows="3" />
        </a-form-item>
        <a-form-item label="名额 JSON">
          <a-textarea v-model:value="ruleForm.quotaJson" :rows="3" />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal v-model:open="publicityModalOpen" title="新建评优公示" :confirm-loading="submitting" ok-text="创建公示" @ok="submitPublicity">
      <a-form layout="vertical">
        <div class="form-grid">
          <a-form-item label="批次 ID" required>
            <a-input-number v-model:value="publicityForm.batchId" :min="1" style="width: 100%" />
          </a-form-item>
          <a-form-item label="公示类型">
            <a-input v-model:value="publicityForm.publicityType" />
          </a-form-item>
          <a-form-item label="开始时间" required>
            <input v-model="publicityForm.startAt" class="ant-input" type="datetime-local" />
          </a-form-item>
          <a-form-item label="结束时间" required>
            <input v-model="publicityForm.endAt" class="ant-input" type="datetime-local" />
          </a-form-item>
        </div>
        <a-form-item label="标题" required>
          <a-input v-model:value="publicityForm.title" />
        </a-form-item>
        <a-form-item label="内容" required>
          <a-textarea v-model:value="publicityForm.content" :rows="5" />
        </a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}
</style>