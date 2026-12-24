import type { HTMLAttributes } from 'react';

export interface SkeletonProps extends HTMLAttributes<HTMLDivElement> {
  rounded?: 'sm' | 'md' | 'full';
}

const ROUNDED_CLASSES: Record<NonNullable<SkeletonProps['rounded']>, string> = {
  sm: 'rounded-[var(--bb-radius-sm)]',
  md: 'rounded-[var(--bb-radius-md)]',
  full: 'rounded-[var(--bb-radius-full)]',
};

export function Skeleton({ rounded = 'sm', className = '', ...rest }: SkeletonProps) {
  return (
    <div
      aria-busy="true"
      aria-hidden="true"
      className={['bb-skeleton block', ROUNDED_CLASSES[rounded], className].filter(Boolean).join(' ')}
      {...rest}
    />
  );
}
