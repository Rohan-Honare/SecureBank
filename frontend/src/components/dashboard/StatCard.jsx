import { animate } from 'framer-motion';
import { useEffect, useState } from 'react';
import { money, number } from '../../utils/format';
import { Card } from '../common/ui';

function useCounter(target) {
  const [value, setValue] = useState(0);
  useEffect(() => {
    const controls = animate(0, target, { duration: 0.8, onUpdate: setValue });
    return () => controls.stop();
  }, [target]);
  return value;
}

export default function StatCard({ title, value, icon: Icon, currency, hidden, action }) {
  const target = Number(value ?? 0);
  const current = useCounter(target);
  return (
    <Card whileHover={{ y: -3 }}>
      <div className="flex items-center justify-between text-sm text-slate-500 dark:text-slate-400">
        <span>{title}</span>
        <span className="flex gap-2">{action}{Icon && <Icon size={18} />}</span>
      </div>
      <p className="mt-2 text-2xl font-bold tabular-nums">
        {hidden ? '••••••' : currency ? money(current === target ? value : current) : number(Math.round(current))}
      </p>
    </Card>
  );
}
