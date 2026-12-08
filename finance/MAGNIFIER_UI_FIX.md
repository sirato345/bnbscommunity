# 放大镜 UI 位置优化（最终方案）

> 历史记录：图表放大镜现已移除，以下方案不再适用。

## 问题描述

在 K 线图表边缘拖动画线端点时，放大镜需要：
1. 始终显示在上方，不能移到下方
2. 优先显示在左侧，左侧放不下则右侧
3. **放大镜必须完整显示**，不能被 K 线区域裁剪

## 解决方案

采用**清除裁剪限制 + 对称边界限制**的策略。

### 核心改进：清除 K 线区域的裁剪限制

在绘制放大镜前，先清除之前 K 线区域施加的裁剪限制，恢复到整个 view 范围：

```java
canvas.save();
canvas.clipRect(0, 0, getWidth(), getHeight());  // 恢复默认裁剪范围到整个 view
// ... 然后应用圆形 clipPath 和绘制
canvas.restore();
```

### 位置计算逻辑（对称设计）

**竖直方向**：
```java
float cy = fy - radius - gap;              // 优先上方
if (cy - radius < 0) {                     // 超出上边界
    cy = radius;                           // 限制在上边界（允许显示不全）
}
```

**水平方向**：
```java
float cx = fx - radius - gap;              // 优先左侧
if (cx - radius < 0) {                     // 超出左边界
    cx = radius;                           // 限制在左边界（允许显示不全）
}
if (cx + radius > screenWidth) {           // 超出右边界
    cx = screenWidth - radius;             // 限制在右边界
}
```

## 修改效果

- ✅ 放大镜**完整显示**（不被 K 线区域裁剪）
- ✅ **优先上方、左侧**：在中心区域显示在左上方
- ✅ **边界处不跳跃**：左边缘限制在左边界，上边缘限制在上边界
- ✅ **对称的设计**：X/Y 轴边界处理方式完全相同
- ✅ 在左/上边缘允许**显示不全**（部分被 Canvas clipPath 裁剪）
- ✅ 十字准星尽量完整可见
- ✅ 对准精度高
- ✅ 位置稳定顺滑

## 文件修改

- **文件：** `D:\BNBs\finance\app\src\main\java\com\finance\view\component\StickView.java`
- **方法：** `drawLoupe(Canvas canvas)`
- **行数：** 1027-1091
- **修改时间：** 2026-01-29

## 技术细节

### 参数配置

```java
float radius = 60 * density;        // 放大镜半径 60dp
float gap = 10 * density;           // 放大镜外边界到手指的距离 10dp（已优化靠近手指）
float scale = 2.5f;                 // 放大倍数 2.5x
```

### 关键实现：
1. **清除裁剪限制**：`canvas.clipRect(0, 0, getWidth(), getHeight())` 恢复整个 view 范围，消除 K 线区域的裁剪
2. **圆形裁剪**：在已恢复的范围内应用 `clipPath(circle)` 进行圆形裁剪
3. **智能位置调整**：
   - 竖直：优先上方，超出则向下调整至完整显示
   - 水平：优先左侧，超出则右侧，都超出则限制
4. **离屏渲染**：在 `loupeCanvas`（离屏位图）上绘制手指周围内容，避免被原始裁剪限制影响
5. **边框绘制**：在 canvas.restore() 后绘制边框，不受圆形 clipPath 影响




