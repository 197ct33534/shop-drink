package co.yixiang.yshop.module.order.convert.storeorder;

import co.yixiang.yshop.module.order.controller.admin.storeorder.vo.CounterHistoryExcelVO;
import co.yixiang.yshop.module.order.controller.admin.storeorder.vo.GuestDeliveryOrderExcelVO;
import co.yixiang.yshop.module.order.controller.admin.storeorder.vo.GuestDeskOrderExcelVO;
import co.yixiang.yshop.module.order.controller.admin.storeorder.vo.GuestOrderExcelVO;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskOrderQuery.ExportOrder;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskOrderQuery.QueueItem;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.stream.Collectors;

/** Đổi đơn gọi bằng QR thành dòng Excel, dùng cùng cách gọi với màn hình Admin. */
public final class GuestOrderExcelConvert {
    private GuestOrderExcelConvert() {}

    public static GuestDeskOrderExcelVO desk(ExportOrder order) {
        var row = atDesk(new GuestDeskOrderExcelVO(), order);
        row.setTableLabel(order.tableLabel());
        row.setRefunded(order.refunded().signum() > 0 ? order.refunded() : null);
        return row;
    }

    public static CounterHistoryExcelVO counter(ExportOrder order) {
        var row = atDesk(new CounterHistoryExcelVO(), order);
        row.setPlace(order.tableLabel());
        row.setSource("COUNTER".equals(order.orderSource()) ? "Nhân viên nhập" : "Khách quét QR");
        var collected = order.collected() != null ? order.collected()
                : "UNPAID".equals(order.paymentStatus()) ? null : order.total();
        row.setCollected(collected);
        if (!"CANCELED".equals(order.preparationStatus())) {
            row.setRemaining(collected == null ? order.total() : order.total().subtract(collected));
        }
        if (order.refunded().signum() > 0) {
            row.setRefunded(order.refunded());
            row.setRefundMethod(PayTypeEnum.describe(order.refundMethod()));
            row.setRefundTime(order.refundTime());
        }
        return row;
    }

    private static <T extends GuestOrderExcelVO> T atDesk(T row, ExportOrder order) {
        fill(row, order);
        row.setPreparationStatus(preparation(order.preparationStatus(), "Sẵn sàng", "Đã giao món"));
        // Đơn tại bàn chỉ có phương thức khi đã thu. Trước đó pay_type là giá trị mặc định.
        if ("UNPAID".equals(order.paymentStatus())) {
            row.setPaymentMethod(null);
        }
        return row;
    }

    public static GuestDeliveryOrderExcelVO delivery(ExportOrder order) {
        var row = fill(new GuestDeliveryOrderExcelVO(), order);
        row.setAddress(order.address());
        row.setDistance(BigDecimal.valueOf(order.distanceMeters(), 3));
        row.setDeliveryFee(order.deliveryFee());
        row.setPreparationStatus(preparation(order.preparationStatus(), "Sẵn sàng giao", "Đã giao"));
        return row;
    }

    private static <T extends GuestOrderExcelVO> T fill(T row, ExportOrder order) {
        row.setOrderId(order.orderId());
        row.setNumberId(order.numberId());
        row.setShopName(order.shopName());
        row.setItems(order.items().stream().map(GuestOrderExcelConvert::describe).collect(Collectors.joining("\n")));
        row.setQuantity(order.items().stream().mapToInt(QueueItem::quantity).sum());
        row.setTotal(order.total());
        row.setPaymentStatus(switch (order.paymentStatus()) {
            case "PAID" -> order.refunded().signum() > 0 ? "Đã hoàn một phần" : "Đã thanh toán";
            case "PARTIALLY_PAID" -> "Đã thu một phần";
            case "REFUNDED" -> "Đã hoàn tiền";
            case "REFUND_REVIEW" -> PayTypeEnum.VIETQR_SIMULATED.getValue().equals(order.paymentMethod())
                    ? "Chờ đối soát hoàn tiền" : "Chờ hoàn tiền";
            default -> "Chưa thanh toán";
        });
        row.setPaymentMethod(method(order));
        row.setCreateTime(order.createTime());
        row.setPayTime(order.payTime());
        return row;
    }

    /** Đơn trả bằng nhiều cách ghi rõ từng số tiền, để đối chiếu được với sổ quầy. */
    private static String method(ExportOrder order) {
        var methods = order.collectedBy();
        if (methods.isEmpty()) {
            return PayTypeEnum.describe(order.paymentMethod());
        }
        return methods.size() == 1 ? PayTypeEnum.describe(methods.get(0).method()) : methods.stream()
                .map(part -> PayTypeEnum.describe(part.method()) + " " + "%,d".formatted(new BigInteger(part.amount())).replace(',', '.') + " ₫")
                .collect(Collectors.joining(" + "));
    }

    private static String preparation(String status, String ready, String completed) {
        return switch (status) {
            case "PENDING" -> "Chờ pha chế";
            case "PREPARING" -> "Đang pha chế";
            case "READY" -> ready;
            case "COMPLETED" -> completed;
            case "CANCELED" -> "Đã hủy";
            default -> "Chưa rõ";
        };
    }

    private static String describe(QueueItem item) {
        String options = item.options().isEmpty() ? "" : " (" + String.join(" · ", item.options()) + ")";
        String note = item.note() == null || item.note().isBlank() ? "" : ". Ghi chú: " + item.note();
        String returned = item.returned() == null ? "" : ". Đã hoàn " + item.returned() + " ly";
        return item.quantity() + " × " + item.title() + options + note + returned;
    }
}
