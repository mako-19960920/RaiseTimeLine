import DialogTitle from '@mui/material/DialogTitle';
import IconButton from '@mui/material/IconButton';

type Props = {
  id: string;
  title: string;
  disabled: boolean;
  onClose: () => void;
};

/** モーダルの上の部分（題名と、閉じるボタン） */
export default function ModalTitle({ id, title, disabled, onClose }: Props) {
  return (
    <>
      <DialogTitle id={id} sx={{ fontSize: 18, fontWeight: 700 }}>
        {title}
      </DialogTitle>
      <IconButton
        aria-label="閉じる"
        disabled={disabled}
        onClick={onClose}
        sx={{ position: 'absolute', top: 10, right: 12, width: 40, height: 40 }}
      >
        ×
      </IconButton>
    </>
  );
}
