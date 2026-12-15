package com.multicomix.core.comic

import com.multicomix.core.content.ContentSource

/**
 * 漫画领域标准接口的基座。
 *
 * 通用内容接口 [ContentSource] 负责浏览、搜索、详情、章节/页、取图与登录；
 * 漫画源再按自己支持的能力实现下面这些**可选扩展接口**（搜索筛选、发现、
 * 评论互动、收藏整理、用户、创作者、下载等）。上层用 `source is XxxSource`
 * 判断是否显示入口，而不是看源名或猜一个布尔开关。
 */
interface ComicSource : ContentSource
