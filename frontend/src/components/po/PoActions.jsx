
import Button from "../ui/Button";
import {
    Send,
    CheckCircle,
    PackageCheck,
    XCircle,
    Lock,
    Star,
} from "lucide-react";

export default function PoActions({
                                      status,
                                      onSend,
                                      onConfirm,
                                      onReceiveGoods,
                                      onClose,
                                      onCancel,
                                      onRateSupplier,
                                      supplierName,
                                      loading = false,
                                  }) {
    return (
        <div className="flex flex-wrap gap-3">
            {status === "CREATED" && (
                <>
                    <Button
                        icon={Send}
                        onClick={onSend}
                        loading={loading}
                    >
                        Send PO
                    </Button>

                    <Button
                        variant="danger"
                        icon={XCircle}
                        onClick={onCancel}
                        disabled={loading}
                    >
                        Cancel PO
                    </Button>
                </>
            )}

            {status === "SENT" && (
                <>
                    {/* The supplier accepts in its own portal; this button is only for an
                        acceptance that came by phone or email */}
                    <p className="m-0 flex basis-full items-center gap-2 text-sm text-muted">
                        <span className="journey-pulse inline-block h-2.5 w-2.5 rounded-full bg-amber" aria-hidden="true" />
                        Waiting for {supplierName || "the supplier"} to accept in the supplier portal.
                    </p>
                    <Button
                        variant="secondary"
                        icon={CheckCircle}
                        onClick={onConfirm}
                        loading={loading}
                    >
                        Supplier accepted by phone/email
                    </Button>

                    <Button
                        variant="danger"
                        icon={XCircle}
                        onClick={onCancel}
                        disabled={loading}
                    >
                        Cancel PO
                    </Button>
                </>
            )}

            {status === "CONFIRMED" && (
                <>
                    <Button
                        icon={PackageCheck}
                        onClick={onReceiveGoods}
                        disabled={loading}
                    >
                        Receive Goods
                    </Button>

                    <Button
                        variant="danger"
                        icon={XCircle}
                        onClick={onCancel}
                        disabled={loading}
                    >
                        Cancel PO
                    </Button>
                </>
            )}

            {status === "PARTIALLY_DELIVERED" && (
                <Button
                    icon={PackageCheck}
                    onClick={onReceiveGoods}
                    loading={loading}
                >
                    Receive Goods
                </Button>
            )}

            {status === "DELIVERED" && (
                <>
                    <Button
                        variant="success"
                        icon={Lock}
                        onClick={onClose}
                        loading={loading}
                    >
                        Close PO
                    </Button>

                    <Button
                        variant="accent"
                        icon={Star}
                        onClick={onRateSupplier}
                        disabled={loading}
                    >
                        Rate Supplier
                    </Button>
                </>
            )}
        </div>
    );
}
