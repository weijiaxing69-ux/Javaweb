<script setup>
import { useRouter } from 'vue-router'

/**
 * 统一的返回入口：给了 to 就跳到指定页面，没给就回到浏览器上一页。
 * 放在页面内容顶部，避免用户只能靠主导航离开。
 */
const props = defineProps({
  to: { type: [String, Object], default: null },
  label: { type: String, default: '返回' }
})
const router = useRouter()
function go() {
  // 优先回到真正的上一页，保留来源页面（例如“我的帖子”）的筛选与滚动位置；
  // 没有站内历史时（直接打开链接）再退回到固定目标页。
  const hasInternalHistory = Boolean(window.history.state && window.history.state.back)
  if (hasInternalHistory) router.back()
  else if (props.to) router.push(props.to)
  else router.push('/')
}
</script>

<template>
  <button type="button" class="back-link" @click="go">← {{ label }}</button>
</template>
