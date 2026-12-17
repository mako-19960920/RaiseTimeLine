import { useState } from 'react';

import Alert from '@mui/material/Alert';
import Button from '@mui/material/Button';
import Dialog from '@mui/material/Dialog';
import DialogActions from '@mui/material/DialogActions';
import DialogContent from '@mui/material/DialogContent';
import Typography from '@mui/material/Typography';

import { getErrorMessage } from '@/api/axios';
import ModalTitle from '@/components/ModalTitle';

type Props = {
  /** 確認の文（1行ずつ） */
  lines: string[];
  okLabel: string;
  /** 確定したときの処理。失敗したら、エラーをこのダイアログに表示する */
  onConfirm: () => Promise<void>;
  onClose: () => void;
};

/** 削除確認ダイアログ（画面設計書 2.11）。表示したいときだけ、親の画面が置く */
export default function ConfirmDialog({ lines, okLabel, onConfirm, onClose }: Props) {
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleConfirm = async () => {
    setError('');
    setSubmitting(true);
    try {
      await onConfirm();
    } catch (e) {
      setError(getErrorMessage(e));
      setSubmitting(false);
    }
  };

  return (
    <Dialog
      open
      fullWidth
      maxWidth="xs"
      role="alertdialog"
      aria-labelledby="confirm-title"
      onClose={() => !submitting && onClose()}
    >
      <ModalTitle id="confirm-title" title="確認" disabled={submitting} onClose={onClose} />
      <DialogContent>
        {lines.map((line) => (
          <Typography key={line}>{line}</Typography>
        ))}
        {error && (
          <Alert severity="error" sx={{ mt: 2 }}>
            {error}
          </Alert>
        )}
      </DialogContent>
      <DialogActions sx={{ justifyContent: 'space-between', px: 3, pb: 2.5 }}>
        {/* まちがって Enter で消さないよう、最初はキャンセルを選んでおく */}
        <Button variant="outlined" autoFocus disabled={submitting} onClick={onClose}>
          キャンセル
        </Button>
        <Button variant="contained" color="error" disabled={submitting} onClick={handleConfirm}>
          {okLabel}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
