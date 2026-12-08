<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { BatchItem, MaterialTypeItem, materialsApi, SubmissionPayload } from '../../api/materials';

const router = useRouter();
const batches = ref<BatchItem[]>([]);
const materialTypes = ref<MaterialTypeItem[]>([]);
const batchId = ref<number | null>(null);
const materialTypeId = ref<number | null>(null);
const form = reactive({ note: '' });
const selectedFile = ref<File | null>(null);
const loading = ref(false);
const message = ref('');

const teacherMaterialTypes = computed(() =>
  materialTypes.value.filter(item => item.submitterRole === 'TEACHER'),
);

function payload(): SubmissionPayload {
  if (batchId.value == null || materialTypeId.value == null) {
    throw new Error('请选择实习批次和巡视材料');
  }
  return {
    batchId: batchId.value,
    materialTypeId: materialTypeId.value,
    contentJson: JSON.stringify({ note: form.note }),
    attachmentFileIds: [],
  };
}

async function submit() {
  loading.value = true;
  message.value = '';
  try {
    const created = await materialsApi.createSubmission(payload());
    if (selectedFile.value) {
      const material = teacherMaterialTypes.value.find(item => item.id === materialTypeId.value);
      const uploaded = await materialsApi.uploadFile(selectedFile.value, {
        materialCode: material?.materialCode ?? 'PATROL_FORM',
      });
      await materialsApi.updateDraft(created.id, {
        ...payload(),
        attachmentFileIds: [uploaded.fileId],
      });
      await materialsApi.submit(created.id, {
        ...payload(),
        attachmentFileIds: [uploaded.fileId],
      });
    } else {
      await materialsApi.submit(created.id, payload());
    }
    message.value = '巡视记录已提交';
    await router.push('/teacher/audits');
  } finally {
    loading.value = false;
  }
}

onMounted(async () => {
  const [batchPage, materialPage] = await Promise.all([
    materialsApi.listBatches(1, 50),
    materialsApi.listMaterialTypes(1, 50),
  ]);
  batches.value = batchPage.items;
  materialTypes.value = materialPage.items;
  batchId.value = batchPage.items[0]?.id ?? null;
  materialTypeId.value = teacherMaterialTypes.value[0]?.id ?? null;
});
</script>

<template>
  <main class="page">
    <div class="page-header">
      <h1>填写巡视情况表</h1>
      <el-button @click="router.back()">返回</el-button>
    </div>

    <el-form label-position="top" class="editor-form">
      <el-form-item label="实习批次">
        <el-select v-model="batchId" class="full-width">
          <el-option
            v-for="batch in batches"
            :key="batch.id"
            :label="batch.batchName"
            :value="batch.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="巡视材料">
        <el-select v-model="materialTypeId" class="full-width">
          <el-option
            v-for="material in teacherMaterialTypes"
            :key="material.id"
            :label="material.materialName"
            :value="material.id"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="巡视记录">
        <el-input
          v-model="form.note"
          type="textarea"
          :rows="10"
          placeholder="填写巡视时间、地点、方式和学生表现"
        />
      </el-form-item>

      <el-form-item label="现场照片或扫描件">
        <input
          type="file"
          accept=".pdf,.doc,.docx,.jpg,.jpeg,.png"
          aria-label="巡视附件"
          @change="event => selectedFile = (event.target as HTMLInputElement).files?.[0] ?? null"
        />
      </el-form-item>

      <el-alert v-if="message" type="success" :title="message" :closable="false" />

      <div class="actions">
        <el-button type="primary" :loading="loading" @click="submit">提交巡视记录</el-button>
      </div>
    </el-form>
  </main>
</template>

<style scoped>
.page {
  padding: 24px;
  max-width: 900px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.page-header h1 {
  margin: 0;
  font-size: 22px;
}

.editor-form {
  background: #fff;
  padding: 24px;
  border-radius: 8px;
}

.full-width {
  width: 100%;
}

.actions {
  display: flex;
  justify-content: flex-end;
}
</style>
