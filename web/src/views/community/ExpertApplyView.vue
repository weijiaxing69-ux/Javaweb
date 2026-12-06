<script setup>
import { ref, computed } from 'vue'
import { applyExpert } from '../../api/community'

const direction = ref('')
const biography = ref('')
const fileIdsText = ref('')
const message = ref('')

const fileIds = computed(() =>
  fileIdsText.value.split(',').map(s => s.trim()).filter(Boolean).map(Number).filter(n => n > 0)
)

async function submit() {
  if (!direction.value.trim()) return alert('请填写申请专业方向')
  try {
    await applyExpert({ direction: direction.value, biography: biography.value, fileIds: fileIds.value })
  } catch (e) { return alert(e.message) }
  message.value = '申请已提交，等待管理员审核'
  direction.value = ''
  biography.value = ''
  fileIdsText.value = ''
}
</script>

<template>
  <div class="apply">
    <h2>申请成为专家</h2>
    <p class="hint">提交后由系统管理员审核你的专业方向与证明材料。</p>
    <div class="form">
      <label>专业方向</label>
      <input v-model="direction" placeholder="如：植物分类与鉴定" />
      <label>个人简介</label>
      <textarea v-model="biography" rows="6" placeholder="介绍你的专业背景与研究经历"></textarea>
      <label>证明附件编号（可选，多个用逗号分隔，需先上传文件取得 fileId）</label>
      <input v-model="fileIdsText" placeholder="如：101,102" />
      <button class="primary" @click="submit">提交申请</button>
    </div>
    <div v-if="message" class="message">{{ message }}</div>
  </div>
</template>

<style scoped>
.apply { padding: 24px; max-width: 560px; }
.hint { color: #888; margin-bottom: 16px; }
.form { display: flex; flex-direction: column; gap: 8px; }
label { font-weight: 600; margin-top: 8px; }
input, textarea { padding: 8px; }
button.primary { margin-top: 16px; padding: 10px; background: #2b7a4b; color: #fff; border: none; border-radius: 4px; cursor: pointer; }
.message { margin-top: 12px; color: #2b7a4b; }
</style>
