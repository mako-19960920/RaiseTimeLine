import { useCallback, useState } from 'react';

/**
 * 「再読み込み」のための番号と、それを1つ増やす関数を返す。
 * 番号を、読み込みをする useEffect の [] の中に入れておくと、増やしたときに読み込みがもう一度動く。
 */
export function useReload(): [reloadCount: number, reload: () => void] {
  const [reloadCount, setReloadCount] = useState(0);
  const reload = useCallback(() => setReloadCount((before) => before + 1), []);
  return [reloadCount, reload];
}
