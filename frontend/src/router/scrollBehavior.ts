export interface SavedScrollPosition {
  left: number;
  top: number;
  behavior?: ScrollBehavior;
}

export function scrollBehavior(
  _to: unknown,
  _from: unknown,
  savedPosition?: SavedScrollPosition,
): SavedScrollPosition {
  return savedPosition ?? { left: 0, top: 0 };
}