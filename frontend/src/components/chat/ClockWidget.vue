<script setup>
import { computed, ref, onMounted, onUnmounted, watch } from 'vue';

const props = defineProps({
  time: { type: String, required: true }, // e.g., '2026-07-15T23:19:00+08:00'
  location: { type: String, default: 'Beijing, China' }
});

const currentTime = ref(new Date(props.time || Date.now()));
let timer = null;

// 解析传入的字符串为 Date 对象，并在本地开始嘀嗒走时
watch(() => props.time, (newVal) => {
  currentTime.value = new Date(newVal);
});

onMounted(() => {
  timer = setInterval(() => {
    // 模拟时间流逝（每秒钟走一下）
    currentTime.value = new Date(currentTime.value.getTime() + 1000);
  }, 1000);
});

onUnmounted(() => {
  if (timer) clearInterval(timer);
});

// 左侧数字面板
const formattedDigitalTime = computed(() => {
  const h = currentTime.value.getHours().toString().padStart(2, '0');
  const m = currentTime.value.getMinutes().toString().padStart(2, '0');
  return `${h}:${m}`;
});

const timeOffset = computed(() => {
  // 简单模拟一下日期偏移，这里根据需求简化
  return '今天, +0hrs';
});

// 右侧模拟表盘角度计算
const hourAngle = computed(() => {
  const h = currentTime.value.getHours() % 12;
  const m = currentTime.value.getMinutes();
  return h * 30 + m * 0.5; // 每小时30度，每分钟额外0.5度
});

const minuteAngle = computed(() => {
  const m = currentTime.value.getMinutes();
  const s = currentTime.value.getSeconds();
  return m * 6 + s * 0.1; // 每分钟6度，每秒额外0.1度
});

const secondAngle = computed(() => {
  return currentTime.value.getSeconds() * 6; // 每秒6度
});

// 刻度盘数字 (1-12)
const clockNumbers = [12, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11];

function getNumberStyle(num) {
  // 12在顶部即 0度 (12被替换为0参与计算)
  const angle = (num === 12 ? 0 : num) * 30;
  const rad = (angle - 90) * (Math.PI / 180); // 减去90度因为0度在3点钟方向，我们要从12点(顶部)开始
  const radius = 32; // 半径
  const x = Math.cos(rad) * radius;
  const y = Math.sin(rad) * radius;
  return {
    transform: `translate(${x}px, ${y}px)`
  };
}
</script>

<template>
  <div class="clock-widget">
    <!-- 左侧：数字面板 -->
    <div class="digital-panel">
      <div class="time-text">{{ formattedDigitalTime }}</div>
      <div class="location-text">{{ location }}</div>
      <div class="offset-text">{{ timeOffset }}</div>
    </div>

    <!-- 右侧：物理表盘 -->
    <div class="analog-clock">
      <!-- 刻度数字 -->
      <div class="clock-face">
        <span 
          v-for="num in clockNumbers" 
          :key="num" 
          class="clock-number"
          :style="getNumberStyle(num)"
        >
          {{ num }}
        </span>
      </div>

      <!-- 表针 -->
      <div class="hands-container">
        <!-- 时针 -->
        <div class="hand hour-hand" :style="{ transform: `rotate(${hourAngle}deg)` }">
          <div class="hour-indicator"></div>
        </div>
        <!-- 分针 -->
        <div class="hand minute-hand" :style="{ transform: `rotate(${minuteAngle}deg)` }">
          <div class="minute-indicator"></div>
        </div>
        <!-- 秒针 -->
        <div class="hand second-hand" :style="{ transform: `rotate(${secondAngle}deg)` }">
          <div class="second-indicator"></div>
          <div class="second-tail"></div>
        </div>
        <!-- 中心圆点 -->
        <div class="center-dot"></div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.clock-widget {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #1a1a1a;
  border: 1px solid rgba(255, 255, 255, 0.05);
  border-radius: 16px;
  padding: 16px 20px;
  width: 320px;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.2);
  margin-top: 12px;
  margin-bottom: 4px;
}

/* 数字面板 */
.digital-panel {
  display: flex;
  flex-direction: column;
}

.time-text {
  font-size: 36px;
  font-weight: 500;
  color: #ffffff;
  letter-spacing: 0.5px;
  line-height: 1.1;
  margin-bottom: 6px;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
}

.location-text {
  font-size: 14px;
  color: #a0a0a5;
  margin-bottom: 2px;
}

.offset-text {
  font-size: 12px;
  color: #707075;
}

/* 物理表盘 */
.analog-clock {
  position: relative;
  width: 86px;
  height: 86px;
  border-radius: 50%;
  background: #1e1e1e;
  border: 2px solid #2c2c2e;
  display: flex;
  align-items: center;
  justify-content: center;
}

/* 刻度数字 */
.clock-face {
  position: absolute;
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.clock-number {
  position: absolute;
  color: #ffffff;
  font-size: 11px;
  font-weight: 600;
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
  /* x, y will be applied via inline style transform */
}

/* 表针容器 */
.hands-container {
  position: absolute;
  width: 100%;
  height: 100%;
}

.hand {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  display: flex;
  justify-content: center;
  transition: transform 0.1s cubic-bezier(0.4, 2.08, 0.55, 0.44); /* 增加弹性走时效果 */
}

/* 表针绘制（基于中心点向上对齐） */
.hour-indicator {
  position: absolute;
  top: 26%;
  width: 4px;
  height: 24%;
  background-color: #ffffff;
  border-radius: 4px;
}

.minute-indicator {
  position: absolute;
  top: 14%;
  width: 3px;
  height: 36%;
  background-color: #ffffff;
  border-radius: 3px;
  opacity: 0.9;
}

.second-indicator {
  position: absolute;
  top: 10%;
  width: 1.5px;
  height: 40%;
  background-color: #ff3b30; /* 苹果红 */
}

.second-tail {
  position: absolute;
  top: 50%;
  width: 1.5px;
  height: 12%;
  background-color: #ff3b30;
}

/* 中心圆点 */
.center-dot {
  position: absolute;
  top: 50%;
  left: 50%;
  width: 6px;
  height: 6px;
  background-color: #ffffff;
  border-radius: 50%;
  transform: translate(-50%, -50%);
  box-shadow: 0 0 2px rgba(0,0,0,0.5);
  border: 1.5px solid #ff3b30; /* 红色边框盖在白色上面 */
}
</style>
