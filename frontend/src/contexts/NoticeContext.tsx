import { createContext, useCallback, useContext, useState } from 'react';
import type { ReactNode } from 'react';

import Alert from '@mui/material/Alert';
import Snackbar from '@mui/material/Snackbar';

type ShowError = (message: string) => void;

const NoticeContext = createContext<ShowError | null>(null);

/**
 * いいねのように、エラーを書く場所が画面に無い操作のエラーを、画面の下に少しの間だけ表示する。
 * 入力欄があるときは、ここではなく、入力欄の近くに表示する。
 */
export function NoticeProvider({ children }: { children: ReactNode }) {
  const [message, setMessage] = useState('');
  const [open, setOpen] = useState(false);

  const showError = useCallback((text: string) => {
    setMessage(text);
    setOpen(true);
  }, []);

  return (
    <NoticeContext.Provider value={showError}>
      {children}
      <Snackbar
        open={open}
        autoHideDuration={6000}
        onClose={(_, reason) => {
          // 画面のほかの場所を押しただけでは消さない（読む前に消えないように）
          if (reason !== 'clickaway') setOpen(false);
        }}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}
      >
        <Alert severity="error" variant="filled" onClose={() => setOpen(false)}>
          {message}
        </Alert>
      </Snackbar>
    </NoticeContext.Provider>
  );
}

/** エラーを画面の下に表示する関数を返す */
export function useShowError(): ShowError {
  const showError = useContext(NoticeContext);
  if (!showError) {
    throw new Error('useShowError は NoticeProvider の中で使ってください');
  }
  return showError;
}
