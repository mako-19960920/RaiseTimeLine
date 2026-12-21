import Alert from '@mui/material/Alert';
import Button from '@mui/material/Button';

/** 読み込みに失敗したときの表示。「再読み込み」で、同じ読み込みをやり直す（どの画面でも同じ形にする） */
export default function LoadError({ message, onReload }: { message: string; onReload: () => void }) {
  return (
    <Alert
      severity="error"
      action={
        <Button color="inherit" size="small" onClick={onReload}>
          再読み込み
        </Button>
      }
    >
      {message}
    </Alert>
  );
}
