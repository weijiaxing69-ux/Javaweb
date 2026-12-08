<script>
// 移动端根组件：不在这里维护登录态，具体页面通过 services/http.js
// 统一携带 Session Cookie 和 CSRF Token。
export default {}
</script>
<style>
/* 全局基础样式；页面私有样式写在各自组件的 scoped style 中。 */
page{font-family:system-ui,"Microsoft YaHei",sans-serif;background:#f4f7f4;color:#203d2c}
.page{padding:32rpx}
.title{font-size:42rpx;font-weight:bold;margin-bottom:24rpx}
.text{font-size:30rpx;line-height:1.8;margin:20rpx 0}
button{margin:20rpx 0;font-size:28rpx}
</style>
