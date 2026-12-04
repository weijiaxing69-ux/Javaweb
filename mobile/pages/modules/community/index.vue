<script setup>
// 社区与专家服务工作台入口：按功能聚合导航到各子页面。
function go(url) {
  uni.navigateTo({ url })
}

const groups = [
  {
    title: '社区互动',
    icon: '💬',
    color: '#2b7a4b',
    entries: [
      { title: '社区帖子', desc: '浏览、发布、评论与点赞', url: '/pages/modules/community/posts/index' },
      { title: '专家问答', desc: '提问、分派、答复与复核', url: '/pages/modules/community/questions/index' },
      { title: '申请专家', desc: '提交专家资格申请', url: '/pages/modules/community/apply/index' },
      { title: '专家目录', desc: '浏览平台认证专家', url: '/pages/modules/community/experts/index' },
    ]
  },
  {
    title: '内容治理',
    icon: '🛡️',
    color: '#e67e22',
    entries: [
      { title: '举报管理', desc: '查看与处理用户举报', url: '/pages/modules/community/reports/index' },
      { title: '内容审核', desc: '审核帖子与内容版本', url: '/pages/modules/community/reviews/index' },
      { title: '申请审核', desc: '审核专家资格申请', url: '/pages/modules/community/applications/index' },
      { title: '专业复核', desc: '出具物种鉴定复核结论', url: '/pages/modules/community/verifications/index' },
    ]
  }
]
</script>

<template>
  <view class="page">
    <view class="banner">
      <text class="banner-title">森知 · 社区</text>
      <text class="banner-sub">野生动植物识别与知识服务社区</text>
    </view>

    <view v-for="(g, gi) in groups" :key="gi" class="group">
      <view class="group-head">
        <text class="group-icon">{{ g.icon }}</text>
        <text class="group-title">{{ g.title }}</text>
      </view>
      <view class="grid">
        <view v-for="(e, i) in g.entries" :key="i" class="card" @click="go(e.url)">
          <view class="dot" :style="{ background: g.color }" />
          <text class="title">{{ e.title }}</text>
          <text class="desc">{{ e.desc }}</text>
        </view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.page { padding: 24rpx; background: #f6f8f7; min-height: 100vh; }
.banner { background: linear-gradient(135deg, #2b7a4b, #4caf7d); border-radius: 24rpx; padding: 40rpx 32rpx; margin-bottom: 32rpx; box-shadow: 0 8rpx 24rpx rgba(43, 122, 75, .25); }
.banner-title { color: #fff; font-size: 44rpx; font-weight: 700; display: block; margin-bottom: 12rpx; }
.banner-sub { color: rgba(255,255,255,.85); font-size: 26rpx; display: block; }
.group { margin-bottom: 32rpx; }
.group-head { display: flex; align-items: center; gap: 12rpx; margin-bottom: 20rpx; }
.group-icon { font-size: 32rpx; }
.group-title { font-size: 30rpx; font-weight: 600; color: #333; }
.grid { display: flex; flex-wrap: wrap; gap: 20rpx; }
.card { width: calc(50% - 10rpx); box-sizing: border-box; background: #fff; border-radius: 20rpx; padding: 28rpx; box-shadow: 0 4rpx 16rpx rgba(0,0,0,.05); position: relative; overflow: hidden; }
.dot { width: 12rpx; height: 12rpx; border-radius: 50%; position: absolute; top: 24rpx; right: 24rpx; }
.title { font-size: 30rpx; font-weight: 600; color: #222; display: block; margin-bottom: 10rpx; }
.desc { font-size: 24rpx; color: #999; display: block; line-height: 1.5; }
</style>
