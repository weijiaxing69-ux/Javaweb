# E-R 图目录说明

## 当前有效资料

- `最终版/`：当前 17 页 E-R 设计，包含 `.dot`、`.svg`、`final-er-model.json` 和 `final-layout.json`。
- `最终版/森知平台-最终ER图-定稿.vsdx`：唯一推荐交付的 Visio 定稿。
- `ER图预览目录.html`：浏览器打开后可查看当前 17 页 SVG。

## 历史资料

- `历史版本/初版预览/`：早期 15 页概念设计、预览图、旧 Visio 和初版生成脚本。
- `历史版本/Visio中间版本/`：最终设计过程中产生的 Visio 中间稿。

历史资料仅用于追溯，不应在报告或答辩中作为当前版本引用。

## 生成工具

- `build-final-er.py`：根据初期 `er-model.json` 构建最终概念模型。
- `layout-final-er.mjs`：为最终模型计算 SVG 布局，需要设置 `ER_VIZ_MODULE`。
- `draw-final-visio.ps1`：可从布局数据重新生成 Visio 图。
- `er-model.json`、`er-layout.json`：初版模型与布局输入。

生成物可由上述脚本重建，不要手工在 `最终版/` 中混入其他版本。
