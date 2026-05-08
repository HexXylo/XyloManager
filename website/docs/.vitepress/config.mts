import { defineConfig } from "vitepress";

// https://vitepress.dev/reference/site-config
export default defineConfig({
  base: "/XyloManager/",
  title: "XyloManager",
  description:
    "XyloManager is an Android application designed to provide deeper control over apps and the system.",

  // 国际化配置
  locales: {
    root: {
      label: "English",
      lang: "en-US",
      themeConfig: {
        nav: [
          { text: "Guide", link: "/guide/what-is-xylo-manager" },
          { text: "Plugin", link: "/plugin/what-is-plugin" },
          {
            text: "Download",
            link: "https://github.com/fahrez182/XyloManager/releases",
          },
        ],
        sidebar: [
          {
            text: "Guide",
            items: [
              {
                text: "What is Xylo Manager?",
                link: "/guide/what-is-xylo-manager",
              },
              { text: "User Manual", link: "/guide/user-manual" },
              { text: "FAQ", link: "/guide/faq" },
            ],
          },
          {
            text: "Plugin",
            items: [
              { text: "What is Plugin?", link: "/plugin/what-is-plugin" },
              {
                text: "Re-ignite (Reboot System)",
                link: "/plugin/re-ignite",
              },
            ],
          },
        ],
        socialLinks: [
          { icon: "github", link: "https://github.com/fahrez182/XyloManager" },
        ],
      }
    },
    zh: {
      label: "简体中文",
      lang: "zh-CN",
      link: "/zh/",
      themeConfig: {
        nav: [
          { text: "指南", link: "/zh/guide/what-is-xylo-manager" },
          { text: "插件", link: "/zh/plugin/what-is-plugin" },
          {
            text: "下载",
            link: "https://github.com/fahrez182/XyloManager/releases",
          },
        ],
        sidebar: [
          {
            text: "指南",
            items: [
              {
                text: "什么是 Xylo Manager？",
                link: "/zh/guide/what-is-xylo-manager",
              },
              { text: "用户手册", link: "/zh/guide/user-manual" },
              { text: "常见问题", link: "/zh/guide/faq" },
            ],
          },
          {
            text: "插件",
            items: [
              { text: "什么是插件？", link: "/zh/plugin/what-is-plugin" },
              { text: "Re-ignite（重启系统）", link: "/zh/plugin/re-ignite" },
            ],
          },
        ],
        socialLinks: [
          { icon: "github", link: "https://github.com/fahrez182/XyloManager" },
        ],
      }
    },
  },
});
