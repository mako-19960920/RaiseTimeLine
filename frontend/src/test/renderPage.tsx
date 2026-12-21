import { render } from '@testing-library/react';
import type { ReactElement } from 'react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router';

import type { UserSummary } from '@/api/users';
import { AuthProvider } from '@/contexts/AuthContext';
import { NoticeProvider } from '@/contexts/NoticeContext';
import { saveToken, saveUser } from '@/utils/authStorage';

/** ほかの画面へ移ったことを確かめるため、移った先の URL を文字で出す */
function MovedTo() {
  return <p>移った先：{useLocation().pathname}</p>;
}

/** 部品や画面を、本物（main.tsx）と同じように、ログインの状態・お知らせ・画面の移動が使える中に表示する */
export function renderPage(element: ReactElement) {
  return render(
    <MemoryRouter>
      <AuthProvider>
        <NoticeProvider>
          <Routes>
            <Route path="/" element={element} />
            <Route path="*" element={<MovedTo />} />
          </Routes>
        </NoticeProvider>
      </AuthProvider>
    </MemoryRouter>,
  );
}

/** この人でログインした状態にする。renderPage の前に呼ぶ */
export function loginAs({ id, username, displayName }: UserSummary) {
  saveToken('token');
  saveUser({ id, username, displayName });
}
