// @nuxt/eslint generates the base configuration (Vue, TypeScript, Nuxt conventions)
// into .nuxt when Nuxt prepares the project (npm install or nuxt prepare).
import withNuxt from './.nuxt/eslint.config.mjs'

// components/ui holds shadcn-vue components, copied in by `npx shadcn-vue@2.7.0 add <name>`.
// They are vendored code: re-adding a component overwrites it, so it is not linted.
export default withNuxt({ ignores: ['components/ui/**'] })
