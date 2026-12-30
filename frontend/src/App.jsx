import { Navigate, Route, Routes } from "react-router-dom";
import Layout from "./components/layout/Layout";
import SignIn from "./pages/SignIn";
import Dashboard from "./pages/Dashboard";
import Requisitions from "./pages/Requisitions";
import RequisitionNew from "./pages/RequisitionNew";
import RequisitionDetail from "./pages/RequisitionDetail";
import Approvals from "./pages/Approvals";
import PurchaseOrders from "./pages/PurchaseOrders";
import PurchaseOrderNew from "./pages/PurchaseOrderNew";
import PurchaseOrderDetail from "./pages/PurchaseOrderDetail";
import Suppliers from "./pages/Suppliers";
import Reports from "./pages/Reports";
import AuditLog from "./pages/AuditLog";
import SupplierOrders from "./pages/SupplierOrders";
import SupplierOrderDetail from "./pages/SupplierOrderDetail";
import SupplierCatalog from "./pages/SupplierCatalog";
import ForgotPassword from "./pages/ForgotPassword";
import Complaints from "./pages/Complaints";
import Payments from "./pages/Payments";
import RolesAccess from "./pages/RolesAccess";
import AdminSettings from "./pages/AdminSettings";
import Users from "./pages/Users";
import SupplierInvoices from "./pages/SupplierInvoices";
import SupplierPartnership from "./pages/SupplierPartnership";
import SupplierScorecard from "./pages/SupplierScorecard";
import Quotations from "./pages/Quotations";
import SupplierQuotations from "./pages/SupplierQuotations";

export default function App() {
  return (
    <Routes>
      <Route path="/sign-in" element={<SignIn />} />
      <Route path="/forgot-password" element={<ForgotPassword />} />

      {/* Every page inside Layout gets the sidebar and top bar, and needs a signed-in user */}
      <Route element={<Layout />}>
        <Route path="/dashboard" element={<Dashboard />} />
        <Route path="/requisitions" element={<Requisitions />} />
        <Route path="/requisitions/new" element={<RequisitionNew />} />
        <Route path="/requisitions/:id" element={<RequisitionDetail />} />
        <Route path="/approvals" element={<Approvals />} />
        <Route path="/purchase-orders" element={<PurchaseOrders />} />
        <Route path="/purchase-orders/new" element={<PurchaseOrderNew />} />
        <Route path="/purchase-orders/:id" element={<PurchaseOrderDetail />} />
        <Route path="/suppliers" element={<Suppliers />} />
        <Route path="/quotations" element={<Quotations />} />
        <Route path="/reports" element={<Reports />} />
        <Route path="/audit-log" element={<AuditLog />} />
        <Route path="/payments" element={<Payments />} />
        <Route path="/complaints" element={<Complaints />} />
        <Route path="/roles" element={<RolesAccess />} />
        <Route path="/users" element={<Users />} />
        <Route path="/settings" element={<AdminSettings />} />
        <Route path="/supplier/orders" element={<SupplierOrders />} />
        <Route path="/supplier/orders/:id" element={<SupplierOrderDetail />} />
        <Route path="/supplier/catalog" element={<SupplierCatalog />} />
        <Route path="/supplier/invoices" element={<SupplierInvoices />} />
        <Route path="/supplier/complaints" element={<Complaints />} />
        <Route path="/supplier/partnership" element={<SupplierPartnership />} />
        <Route path="/supplier/scorecard" element={<SupplierScorecard />} />
        <Route path="/supplier/quotations" element={<SupplierQuotations />} />
      </Route>

      {/* Any other address (including /) goes to the dashboard, or to sign-in if nobody is signed in */}
      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  );
}