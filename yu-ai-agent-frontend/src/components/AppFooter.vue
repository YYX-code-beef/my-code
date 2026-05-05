<template>
  <footer class="app-footer">
    <div class="footer-bottom">
      <p>© {{ currentYear }} AI超级智能体应用平台 - 让AI为你服务</p>
    </div>
  </footer>
</template>

<script setup>
import { computed } from 'vue'

// 计算当前年份
const currentYear = computed(() => new Date().getFullYear())
</script>

<style scoped>
.app-footer {
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(10px);
  padding: 24px 0;
  color: #666;
  border-top: 1px solid rgba(0, 0, 0, 0.05);
  width: 100%;
  margin-top: auto;
  position: relative;
  z-index: 2;
}

.footer-bottom {
  text-align: center;
  color: #718096;
  font-size: 0.9rem;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .app-footer {
    padding: 20px 0;
  }
  
  .footer-bottom {
    font-size: 0.85rem;
  }
}

@media (max-width: 480px) {
  .app-footer {
    padding: 16px 0;
  }
  
  .footer-bottom {
    font-size: 0.8rem;
  }
}
</style> 