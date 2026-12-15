import { createElement, type ComponentType } from 'react'
import type { RouteObject } from 'react-router'

type PageProps<P> = Record<string, never> extends P ? [props?: P] : [props: P]

/**
 * Route fragment that loads a page on first visit, so each page ships in its own chunk.
 * `load` must resolve to the page component, for example
 * `lazyPage(() => import('./pages/X').then((m) => m.X))`; pass props when the page needs them.
 */
export function lazyPage<P extends object>(
  load: () => Promise<ComponentType<P>>,
  ...args: PageProps<P>
): Pick<RouteObject, 'lazy'> {
  const [props] = args
  return {
    lazy: async () => {
      const Page = await load()
      return { element: createElement(Page, props as P) }
    },
  }
}
