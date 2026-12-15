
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
                    <Button
                        icon={CheckCircle}
                        onClick={onConfirm}
                        loading={loading}
                    >
                        Confirm PO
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
