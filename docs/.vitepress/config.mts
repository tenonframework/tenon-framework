import { defineConfig } from 'vitepress'
import type { DefaultTheme } from 'vitepress'

// Tenon Framework documentation, built with VitePress (https://vitepress.dev/).
// English is the default locale (root); Simplified Chinese lives under /zh/.
// Locale-specific themeConfig is shallow-merged on top of the shared themeConfig below.
export default defineConfig({
  title: 'Tenon Framework',
  description: 'A lightweight Java web framework built on Guice 7, Undertow and Tomcat — complete documentation',
  // '/' for local dev and custom domains; CI sets VITEPRESS_BASE for GitHub project Pages.
  base: process.env.VITEPRESS_BASE || '/',
  cleanUrls: true,
  lastUpdated: true,
  ignoreDeadLinks: false,

  head: [
    ['meta', { name: 'theme-color', content: '#2e8b7a' }],
    ['meta', { name: 'og:title', content: 'Tenon Framework Documentation' }],
    ['meta', { name: 'og:description', content: 'A lightweight Java web framework built on Guice 7, Undertow and Tomcat' }],
  ],

  locales: {
    root: {
      label: 'English',
      lang: 'en-US',
      title: 'Tenon Framework',
      description: 'A lightweight Java web framework built on Guice 7, Undertow and Tomcat — complete documentation',
      themeConfig: {
        nav: [
          { text: 'Guide', link: '/guide/getting-started', activeMatch: '/guide/' },
          { text: 'Reference', link: '/reference/config', activeMatch: '/reference/' },
          { text: 'Changelog', link: '/changelog', activeMatch: '^/changelog' },
        ],
        sidebar: enSidebar(),
        outline: { level: [2, 3], label: 'On this page' },
        footer: {
          message: 'Tenon Framework · docs built with <a href="https://vitepress.dev/">VitePress</a>',
          copyright: 'Copyright © 2026 Tang',
        },
        docFooter: { prev: 'Previous', next: 'Next' },
        returnToTopLabel: 'Return to top',
        sidebarMenuLabel: 'Menu',
        darkModeSwitchLabel: 'Theme',
        lightModeSwitchTitle: 'Switch to light mode',
        darkModeSwitchTitle: 'Switch to dark mode',
        langMenuLabel: 'Language',
      },
    },
    zh: {
      label: '简体中文',
      lang: 'zh-CN',
      link: '/zh/',
      title: 'Tenon Framework',
      description: '基于 Guice、Undertow 与 Tomcat 的轻量级 Java Web 框架 — 完整使用文档',
      themeConfig: {
        nav: [
          { text: '指南', link: '/zh/guide/getting-started', activeMatch: '/zh/guide/' },
          { text: '参考手册', link: '/zh/reference/config', activeMatch: '/zh/reference/' },
          { text: '发版日志', link: '/zh/changelog', activeMatch: '^/zh/changelog' },
        ],
        sidebar: zhSidebar(),
        outline: { level: [2, 3], label: '本页目录' },
        footer: {
          message: 'Tenon Framework · 文档由 <a href="https://vitepress.dev/">VitePress</a> 构建',
          copyright: 'Copyright © 2026 Tang',
        },
        docFooter: { prev: '上一篇', next: '下一篇' },
        returnToTopLabel: '回到顶部',
        sidebarMenuLabel: '目录',
        darkModeSwitchLabel: '主题',
        lightModeSwitchTitle: '切换到浅色模式',
        darkModeSwitchTitle: '切换到深色模式',
        langMenuLabel: '切换语言',
      },
      markdown: {
        container: {
          tipLabel: '提示',
          warningLabel: '警告',
          dangerLabel: '危险',
          infoLabel: '信息',
          detailsLabel: '详细信息',
        },
        codeCopyButton: { tooltipText: '复制代码', copiedText: '已复制' },
      },
    },
  },

  themeConfig: {
    logo: '/logo.svg',
    siteTitle: 'Tenon',
    search: {
      provider: 'local',
      options: {
        locales: {
          zh: {
            translations: {
              button: { buttonText: '搜索文档', buttonAriaLabel: '搜索文档' },
              modal: {
                noResultsText: '未找到相关结果',
                resetButtonTitle: '清除查询条件',
                displayDetails: '显示详情',
                backButtonTitle: '返回',
                footer: { selectText: '选择', navigateText: '切换', closeText: '关闭' },
              },
            },
          },
        },
      },
    },
    socialLinks: [
      { icon: 'github', link: 'https://github.com/tenonframework/tenon-framework' },
    ],
    externalLinkIcon: true,
  },

  markdown: {
    lineNumbers: true,
    theme: { light: 'github-light', dark: 'github-dark' },
  },
})

function enSidebar(): DefaultTheme.Sidebar {
  return {
    '/guide/': [
      {
        text: 'Getting started',
        collapsed: false,
        items: [
          { text: 'Introduction', link: '/guide/' },
          { text: 'Quick start', link: '/guide/getting-started' },
          { text: 'Architecture', link: '/guide/architecture' },
          { text: 'Build and run', link: '/guide/build' },
        ],
      },
      {
        text: 'Core',
        collapsed: false,
        items: [
          { text: 'Configuration', link: '/guide/configuration' },
          { text: 'IOC and DI', link: '/guide/ioc' },
          { text: 'Application context', link: '/guide/app-context' },
          { text: 'AOP and transactions', link: '/guide/aop' },
          { text: 'Scoped values: ThreadValue', link: '/guide/thread-value' },
          { text: 'Logging', link: '/guide/logging' },
          { text: 'Runtime plugins', link: '/guide/plugins' },
        ],
      },
      {
        text: 'Web layer',
        collapsed: false,
        items: [
          { text: 'Pluggable server SPI', link: '/guide/web/server' },
          { text: 'MVC and routing', link: '/guide/web/mvc' },
          { text: 'Context / Request / Response', link: '/guide/web/request-response' },
          { text: 'Filters, interceptors, PathMatcher', link: '/guide/web/filter-interceptor' },
          { text: 'File upload', link: '/guide/web/upload' },
          { text: 'File download', link: '/guide/web/download' },
          { text: 'JSON serialization', link: '/guide/web/serialization' },
          { text: 'Graceful shutdown', link: '/guide/web/shutdown' },
        ],
      },
      {
        text: 'Extensions',
        collapsed: false,
        items: [
          { text: 'Extension overview', link: '/guide/extensions/' },
          { text: 'CORS', link: '/guide/extensions/cors' },
          { text: 'i18n', link: '/guide/extensions/i18n' },
          { text: 'Validator', link: '/guide/extensions/validator' },
          { text: 'Static resources', link: '/guide/extensions/static' },
          { text: 'Shiro security', link: '/guide/extensions/shiro' },
          { text: 'OpenAPI 3.1 (Swagger)', link: '/guide/extensions/swagger' },
          { text: 'Embedded Swagger UI', link: '/guide/extensions/swagger-ui' },
        ],
      },
      {
        text: 'Data and testing',
        collapsed: false,
        items: [
          { text: 'Data objects and paging', link: '/guide/data/data-objects' },
          { text: 'MyBatis multi-datasource', link: '/guide/data/mybatis' },
          { text: 'Testing', link: '/guide/testing' },
          { text: 'Example projects', link: '/guide/examples' },
        ],
      },
      {
        text: 'RPC',
        collapsed: false,
        items: [
          { text: 'Remote calls and gRPC', link: '/guide/rpc' },
        ],
      },
    ],
    '/reference/': [
      {
        text: 'Reference',
        collapsed: false,
        items: [
          { text: 'Configuration keys', link: '/reference/config' },
          { text: 'Annotations', link: '/reference/annotations' },
          { text: 'Core API', link: '/reference/api' },
        ],
      },
    ],
  }
}

function zhSidebar(): DefaultTheme.Sidebar {
  return {
    '/zh/guide/': [
      {
        text: '开始',
        collapsed: false,
        items: [
          { text: '框架简介', link: '/zh/guide/' },
          { text: '快速开始', link: '/zh/guide/getting-started' },
          { text: '架构与模块', link: '/zh/guide/architecture' },
          { text: '构建与运行', link: '/zh/guide/build' },
        ],
      },
      {
        text: '核心能力',
        collapsed: false,
        items: [
          { text: '配置体系', link: '/zh/guide/configuration' },
          { text: 'IOC 与依赖注入', link: '/zh/guide/ioc' },
          { text: '应用上下文', link: '/zh/guide/app-context' },
          { text: 'AOP 与事务', link: '/zh/guide/aop' },
          { text: '作用域值 ThreadValue', link: '/zh/guide/thread-value' },
          { text: '日志', link: '/zh/guide/logging' },
          { text: '运行时插件', link: '/zh/guide/plugins' },
        ],
      },
      {
        text: 'Web 层',
        collapsed: false,
        items: [
          { text: '可插拔服务端 SPI', link: '/zh/guide/web/server' },
          { text: 'MVC 与路由', link: '/zh/guide/web/mvc' },
          { text: 'Context / Request / Response', link: '/zh/guide/web/request-response' },
          { text: '过滤器、拦截器与路径匹配', link: '/zh/guide/web/filter-interceptor' },
          { text: '文件上传', link: '/zh/guide/web/upload' },
          { text: '文件下载', link: '/zh/guide/web/download' },
          { text: 'JSON 序列化', link: '/zh/guide/web/serialization' },
          { text: '优雅停机', link: '/zh/guide/web/shutdown' },
        ],
      },
      {
        text: '扩展模块',
        collapsed: false,
        items: [
          { text: '扩展机制总览', link: '/zh/guide/extensions/' },
          { text: 'CORS 跨域', link: '/zh/guide/extensions/cors' },
          { text: '国际化 i18n', link: '/zh/guide/extensions/i18n' },
          { text: '参数校验 Validator', link: '/zh/guide/extensions/validator' },
          { text: '静态资源', link: '/zh/guide/extensions/static' },
          { text: 'Shiro 安全', link: '/zh/guide/extensions/shiro' },
          { text: 'OpenAPI 3.1 文档（Swagger）', link: '/zh/guide/extensions/swagger' },
          { text: '内嵌 Swagger UI', link: '/zh/guide/extensions/swagger-ui' },
        ],
      },
      {
        text: '数据与测试',
        collapsed: false,
        items: [
          { text: '数据对象与分页', link: '/zh/guide/data/data-objects' },
          { text: 'MyBatis 多数据源', link: '/zh/guide/data/mybatis' },
          { text: '测试', link: '/zh/guide/testing' },
          { text: '示例工程导览', link: '/zh/guide/examples' },
        ],
      },
      {
        text: '远程调用',
        collapsed: false,
        items: [
          { text: 'RPC 与 gRPC', link: '/zh/guide/rpc' },
        ],
      },
    ],
    '/zh/reference/': [
      {
        text: '参考手册',
        collapsed: false,
        items: [
          { text: '配置项速查', link: '/zh/reference/config' },
          { text: '注解速查', link: '/zh/reference/annotations' },
          { text: '核心 API 速查', link: '/zh/reference/api' },
        ],
      },
    ],
  }
}
