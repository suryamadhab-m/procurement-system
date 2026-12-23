import { useMemo, useState } from "react";
import { ChevronDown, ChevronUp } from "lucide-react";
import Skeleton from "./Skeleton";
import EmptyState from "./EmptyState";

/*
  columns: [{ key: "poNumber", header: "PO number", align: "left" | "right",
              sortable: true, render: (row) => <b>{row.poNumber}</b> }]
  rows:    array of objects from the API
*/
export default function DataTable({
  columns, rows, loading = false, rowKey = "id", onRowClick,
  emptyTitle, emptyText, emptyAction, minWidth = 640,
}) {
  const [sort, setSort] = useState(null); // { key, dir: "asc" | "desc" }

  const sorted = useMemo(() => {
    if (!sort) return rows;
    return [...rows].sort((a, b) => {
      const x = a[sort.key];
      const y = b[sort.key];
      if (x == null) return 1;
      if (y == null) return -1;
      const result = typeof x === "number" ? x - y : String(x).localeCompare(String(y));
      return sort.dir === "asc" ? result : -result;
    });
  }, [rows, sort]);

  const toggleSort = (key) =>
    setSort((s) => (s?.key === key ? { key, dir: s.dir === "asc" ? "desc" : "asc" } : { key, dir: "asc" }));

  if (loading) return <Skeleton rows={5} />;
  if (!rows.length) return <EmptyState title={emptyTitle} text={emptyText} action={emptyAction} />;

  return (
    <div className="overflow-x-auto">
      <table className="w-full border-collapse text-sm" style={{ minWidth }}>
        <thead>
          <tr className="text-left text-xs text-muted">
            {columns.map((c) => (
              <th key={c.key} className={`px-2 py-2.5 font-semibold ${c.align === "right" ? "text-right" : ""}`}>
                {c.sortable ? (
                  <button
                    type="button"
                    onClick={() => toggleSort(c.key)}
                    className="inline-flex cursor-pointer items-center gap-1 font-semibold hover:text-ink"
                  >
                    {c.header}
                    {sort?.key === c.key && (sort.dir === "asc" ? <ChevronUp size={14} /> : <ChevronDown size={14} />)}
                  </button>
                ) : (
                  c.header
                )}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {sorted.map((row) => (
            <tr
              key={row[rowKey]}
              onClick={onRowClick ? () => onRowClick(row) : undefined}
              className={`border-t border-line-soft transition-colors hover:bg-[#FBF7EF] ${onRowClick ? "cursor-pointer" : ""}`}
            >
              {columns.map((c) => (
                <td key={c.key} className={`px-2 py-3 ${c.align === "right" ? "text-right" : ""}`}>
                  {c.render ? c.render(row) : row[c.key]}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}