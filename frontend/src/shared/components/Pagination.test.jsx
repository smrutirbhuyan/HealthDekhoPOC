import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import Pagination, { paginateItems, usePagination } from './Pagination.jsx';

afterEach(cleanup);

describe('Pagination', () => {
  it('renders accurate ranges and boundary-disables controls', () => {
    const onPageChange = vi.fn();
    const { rerender } = render(<Pagination totalCount={23} page={1} onPageChange={onPageChange} />);
    expect(screen.getByText('1–10 of 23')).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Previous' }).disabled).toBe(true);
    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    expect(onPageChange).toHaveBeenCalledWith(2);
    rerender(<Pagination totalCount={23} page={3} onPageChange={onPageChange} />);
    expect(screen.getByText('21–23 of 23')).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Next' }).disabled).toBe(true);
  });

  it('does not render controls for short or empty lists', () => {
    const { rerender } = render(<Pagination totalCount={10} page={1} onPageChange={vi.fn()} />);
    expect(screen.queryByRole('navigation')).toBeNull();
    rerender(<Pagination totalCount={0} page={1} onPageChange={vi.fn()} />);
    expect(screen.queryByRole('navigation')).toBeNull();
  });

  it('slices final partial pages safely and clamps pages', () => {
    const items = Array.from({ length: 23 }, (_, index) => index + 1);
    expect(paginateItems(items, 3)).toEqual([21, 22, 23]);
    expect(paginateItems(items, 99)).toEqual([21, 22, 23]);
    expect(paginateItems(items, 0)).toEqual(items.slice(0, 10));
  });

  it('resets to page one when resetKey changes', () => {
    function Harness({ resetKey }) {
      const pagination = usePagination([1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11], resetKey);
      return <><span>Page {pagination.page}</span><Pagination totalCount={11} page={pagination.page} onPageChange={pagination.setPage} /></>;
    }
    const { rerender } = render(<Harness resetKey="first" />);
    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    expect(screen.getByText('Page 2')).toBeTruthy();
    rerender(<Harness resetKey="second" />);
    expect(screen.getByText('Page 1')).toBeTruthy();
  });
});
