<template>
  <main class="table-menu">
    <header v-if="screen === 'menu' || loading" class="menu-header">
      <div class="brand-row">
        <span class="brand-mark"><GuestIcon name="cup" /></span>
        <span>Shop Drink</span>
        <span v-if="!loading && !error" class="table-chip">
          <GuestIcon :name="deliveryShopId ? 'bag' : 'qr'" />
          {{ deliveryShopId ? 'Giao hàng' : tableLabel(table) }}
        </span>
      </div>
      <h1 id="guest-menu-title" tabindex="-1">{{ !loading && !error ? shop.name : 'Thực đơn' }}</h1>
      <p v-if="!loading && !error">
        {{ deliveryShopId ? 'Giao hàng mô phỏng' : tableLabel(table) + (canSubmitOrder ? ' · Gọi món tại bàn' : ' · Thực đơn của quán') }}
      </p>
    </header>

    <section v-if="loading" class="loading-state" role="status">
      <p>Đang mở thực đơn của quán…</p>
      <div class="drink-grid" aria-hidden="true">
        <div v-for="slot in 4" :key="slot" class="drink-card skeleton">
          <div class="skeleton-tile"></div>
          <span></span><span></span>
        </div>
      </div>
    </section>

    <section v-else-if="error && screen === 'menu'" class="message-panel" role="alert">
      <span class="message-icon danger"><GuestIcon name="qr" /></span>
      <h2>Chưa mở được thực đơn</h2>
      <p>{{ error }}</p>
      <GuestButton v-if="canRetry" class="control primary" @click="loadMenu">Thử lại</GuestButton>
      <GuestButton v-if="savedReceipts.length" class="control" @click="openOrders">Xem đơn của bạn</GuestButton>
    </section>

    <section v-if="!loading && !error" v-show="screen === 'menu'" class="menu-content" :class="{ 'has-cart': showCartBar }">
      <div v-if="!canSubmitOrder" class="counter-notice">
        <GuestIcon name="info" />
        <div>
          <strong>Quán đang nhận gọi món tại quầy</strong>
          <p>{{ shop.currency === 'VND' ? 'Bạn có thể xem món và giá tại đây.' : 'Bạn có thể xem món tại đây và hỏi giá tại quầy.' }}</p>
        </div>
      </div>

      <div v-else-if="orderingClosed" class="counter-notice closed" role="status">
        <GuestIcon name="info" />
        <div>
          <strong>{{ orderingClosed.message }}</strong>
          <p>Bạn vẫn xem được món và giá, và chọn món trước.</p>
        </div>
      </div>

      <div v-if="savedReceipts.length || pendingOrder || (!canSubmitOrder && draft.length)" class="menu-links">
        <GuestButton v-if="savedReceipts.length || pendingOrder" class="control" @click="openOrders">
          <GuestIcon name="receipt" />{{ pendingOrder ? 'Xem đơn đang gửi' : 'Đơn của bạn' }}
        </GuestButton>
        <GuestButton v-if="!canSubmitOrder && draft.length" class="control" @click="scrollToSection('#guest-cart')">
          <GuestIcon name="bag" />Món đã lưu · {{ cupCount }} ly
        </GuestButton>
      </div>

      <p v-if="orderError && !pendingOrder && !draft.length" class="alert-note" role="alert">{{ orderError }}</p>

      <nav v-if="categories.length" class="category-nav" aria-label="Danh mục thức uống">
        <GuestButton class="control chip" :class="{ selected: activeCategory === null }" :aria-pressed="activeCategory === null"
          @click="showCategory(null)">Tất cả</GuestButton>
        <GuestButton v-for="(category, index) in categories" :key="category.id" class="control chip"
          :class="{ selected: activeCategory === index }" :aria-pressed="activeCategory === index"
          @click="showCategory(index)">{{ category.name }}</GuestButton>
      </nav>

      <section v-if="!categories.length" class="message-panel">
        <DrinkCup class="empty-cup" :size="84" />
        <h2>Thực đơn đang được chuẩn bị</h2>
        <p>Quán chưa có món nào để hiển thị.</p>
        <GuestButton class="control primary" :disabled="sendingOrder" @click="loadMenu">Tải lại thực đơn</GuestButton>
      </section>
      <section v-for="(category, index) in categories" v-show="activeCategory === null || activeCategory === index" :id="'guest-category-' + index" :key="category.id"
        class="menu-category" :aria-labelledby="'category-title-' + index">
        <div class="category-heading">
          <h2 :id="'category-title-' + index">{{ category.name }}</h2>
          <span>{{ category.goodsList.length }} món</span>
        </div>
        <div class="drink-grid">
          <article v-for="item in category.goodsList" :key="item.id" class="drink-card">
            <DrinkCup :src="item.image" :name="item.storeName" fluid />
            <div class="drink-details">
              <h3>{{ item.storeName }}</h3>
              <span>{{ item.displayPrice ? 'từ ' + item.displayPrice : 'Hỏi giá tại quầy' }}</span>
            </div>
            <GuestButton class="drink-action" :disabled="!!pendingOrder"
              :aria-label="(canSubmitOrder ? 'Chọn ' : 'Xem ') + item.storeName"
              @click="openProduct(item.id)">
              <span><GuestIcon :name="canSubmitOrder ? 'plus' : 'arrow'" /></span>
            </GuestButton>
          </article>
        </div>
      </section>
      <div v-if="shopPolicyId" class="menu-links">
        <GuestButton class="control" @click="openPolicy(shopPolicyId)"><GuestIcon name="info" />Thông tin quán và chính sách</GuestButton>
      </div>
    </section>

    <section v-if="screen === 'policy'" id="guest-policy" class="step-page">
      <GuestButton class="control back" @click="closePolicy"><GuestIcon name="back" />Quay lại</GuestButton>
      <header class="step-heading"><h1 tabindex="-1">Thông tin quán và chính sách</h1></header>
      <GuestPolicy v-if="policy" :policy="policy" />
      <div v-else-if="policyError" class="panel" role="alert">
        <p class="alert-note">{{ policyError }}</p>
        <GuestButton class="control" @click="openPolicy(policyWanted)">Thử lại</GuestButton>
      </div>
      <p v-else class="panel" role="status">Đang tải chính sách của quán…</p>
    </section>

    <div v-if="showCartBar && screen === 'menu'" class="cart-bar">
      <div class="cart-summary" aria-live="polite">
        <span :key="cupCount" class="cup-count" :aria-label="cupCount + ' ly'">{{ cupCount }}</span>
        <div>
          <p>{{ quote ? 'Tổng tiền đã kiểm tra' : 'Tạm tính' }}</p>
          <strong>{{ cartTotal || 'Hỏi giá tại quầy' }}</strong>
        </div>
      </div>
      <GuestButton class="control accent" @click="scrollToSection(pendingOrder ? '#guest-orders' : '#guest-cart')">
        {{ pendingOrder ? 'Xem đơn đang gửi' : 'Xem giỏ hàng' }}<GuestIcon name="arrow" />
      </GuestButton>
    </div>

    <section v-if="!loading && !error && draft.length" v-show="screen === 'cart'" id="guest-cart" class="step-page">
      <GuestButton class="control back" @click="goToMenu"><GuestIcon name="back" />Thực đơn</GuestButton>
      <template v-if="!quote || editingCart">
        <header class="step-heading">
          <h1 tabindex="-1">{{ canSubmitOrder ? 'Giỏ hàng' : 'Món đã lưu' }}</h1>
          <p>{{ orderLocation }} · {{ cupCount }} ly</p>
        </header>
        <p v-if="submitLocked && !orderError" class="alert-note cart-closed" role="status">{{ orderingClosed.message }}</p>
        <div class="panel cart-lines">
          <article v-for="line in draft" :key="line.key" class="editable-line">
            <div class="line">
              <DrinkCup :src="imageFor(line)" :name="line.name" :size="52" />
              <div class="line-info">
                <h3>{{ line.name }} × {{ line.quantity }}</h3>
                <p v-if="line.options.length">{{ line.options.join(' · ') }}</p>
                <strong v-if="line.price != null">{{ formatVndPrice(line.price * line.quantity) }}</strong>
              </div>
              <GuestButton class="control remove" :disabled="!!pendingOrder" :aria-label="'Bỏ ' + line.name"
                @click="removeLine(line.key); if (!draft.length) goToMenu()"><GuestIcon name="trash" /></GuestButton>
            </div>
            <label v-if="!deliveryShopId && canSubmitOrder" class="field">
              <span>Ghi chú cho món <small>(không bắt buộc)</small></span>
              <input v-model="line.note" :aria-label="'Ghi chú cho ' + line.name"
                placeholder="Nhập ghi chú cho món" :maxlength="maxNoteLength" :disabled="!!pendingOrder"
                @update:model-value="clearQuote" />
            </label>
          </article>
        </div>
        <template v-if="shop.currency === 'VND'">
          <div v-if="deliveryShopId" class="panel">
            <h2>Điểm giao hàng</h2>
            <div class="option-buttons">
              <GuestButton v-for="destination in deliveryDestinations" :key="destination.id" class="control chip"
                :class="{ selected: destinationId === destination.id }" :aria-pressed="destinationId === destination.id"
                :disabled="!!pendingOrder" @click="selectDestination(destination.id)">{{ destination.label }}</GuestButton>
            </div>
          </div>
          <label v-if="voucherEnabled && !deliveryShopId && canSubmitOrder" class="panel field">
            <span>Mã giảm giá <small>(không bắt buộc)</small></span>
            <input v-model="voucherCode" aria-label="Mã giảm giá" placeholder="Nhập mã giảm giá" :disabled="!!pendingOrder" maxlength="32" />
          </label>
          <div class="panel checkout">
            <div class="total-row"><span>Tạm tính</span><strong>{{ cartTotal }}</strong></div>
            <GuestButton class="control accent full" :disabled="quotePending || !!pendingOrder || (deliveryShopId && !destinationId)" @click="loadQuote">
              {{ quotePending ? 'Đang tính tiền…' : quoteError ? 'Thử lại' : canSubmitOrder ? 'Kiểm tra đơn' : 'Xem tổng tiền' }}
              <GuestIcon name="arrow" />
            </GuestButton>
            <p v-if="quoteError" class="alert-note" role="alert">{{ quoteError }}</p>
          </div>
        </template>
      </template>

      <section v-if="quote && !editingCart" id="guest-quote" aria-live="polite">
        <header class="step-heading">
          <h1 tabindex="-1">{{ canSubmitOrder ? 'Kiểm tra đơn' : 'Tổng tiền tham khảo' }}</h1>
          <p>{{ shop.name }} · {{ orderLocation }}</p>
        </header>
        <div class="panel">
          <div class="panel-heading">
            <h2>{{ cupCount }} ly đã chọn</h2>
            <GuestButton class="control" :disabled="!!pendingOrder" @click="scrollToSection('#guest-cart')">Sửa món</GuestButton>
          </div>
          <GuestOrderLines :image-for="imageFor" :items="reviewItems" :format-price="formatVndPrice" />
        </div>
        <div class="panel checkout">
          <p v-if="deliveryShopId" class="amount-row"><span>Phí giao · {{ quote.distanceMeters }} m</span><strong>{{ formatVndPrice(quote.deliveryFee) }}</strong></p>
          <template v-if="quote.discount">
            <p class="amount-row"><span>Tiền món</span><strong>{{ formatVndPrice(quote.subtotal) }}</strong></p>
            <p class="amount-row"><span>Giảm giá</span><strong>−{{ formatVndPrice(quote.discount) }}</strong></p>
          </template>
          <div class="total-row"><span>Tổng tiền</span><strong>{{ formatVndPrice(quote.total) }}</strong></div>
          <template v-if="canSubmitOrder">
            <p class="amount-row order-term"><span>Nhận món</span><strong>{{ deliveryShopId ? 'Giao tới điểm đã chọn' : 'Phục vụ tại ' + tableLabel(table) }}</strong></p>
            <p class="amount-row order-term"><span>Thanh toán</span><strong>{{ deliveryShopId ? 'Tiền mặt khi nhận hàng' : 'Tiền mặt, chuyển khoản tại quầy' }}</strong></p>
          </template>
          <div v-if="canSubmitOrder && shopPolicyId && !pendingOrder" class="consent">
            <GuestConsent class="consent-label" :checked="agreed" :invalid="agreeMissing" @update="setAgreed">
              Tôi đồng ý với điều kiện đặt món và chính sách của quán, gồm giá, thanh toán, hủy đơn, hoàn tiền và dữ liệu cá nhân.
            </GuestConsent>
            <GuestButton class="control" @click="openPolicy(shopPolicyId)">Xem chính sách</GuestButton>
            <p v-if="agreeMissing" class="alert-note" role="alert">Vui lòng đánh dấu đồng ý trước khi gửi đơn.</p>
          </div>
          <p v-if="submitLocked" class="alert-note" role="status">{{ orderingClosed.message }} Giỏ hàng của bạn vẫn được giữ trên trang này.</p>
          <GuestButton v-if="canSubmitOrder && !pendingOrder" class="control accent full" :disabled="sendingOrder || receiptLoading || submitLocked" @click="submitOrder">
            {{ submitLocked ? 'Quán chưa nhận đơn' : 'Gửi đơn cho quán' }}<GuestIcon v-if="!submitLocked" name="arrow" />
          </GuestButton>
          <p v-else-if="!canSubmitOrder" class="counter-notice">Bạn có thể gọi món tại quầy.</p>
          <GuestButton class="control full" :disabled="quotePending || !!pendingOrder" @click="loadQuote">Cập nhật tổng tiền</GuestButton>
        </div>
      </section>
      <p v-if="orderError && !pendingOrder" id="guest-order-error" class="alert-note" role="alert" tabindex="-1">{{ orderError }}</p>
    </section>

    <section v-if="!loading && (savedReceipts.length || (!error && pendingOrder))" v-show="screen === 'receipt'"
      id="guest-orders" class="step-page" aria-live="polite">
      <GuestButton v-if="!error" class="control back" @click="goToMenu"><GuestIcon name="back" />Thực đơn</GuestButton>
      <GuestButton v-else class="control back" @click="goToMenu"><GuestIcon name="back" />Quay lại</GuestButton>
      <div v-if="!error && pendingOrder" class="panel pending-order">
        <h2 tabindex="-1">Đơn đang chờ xác nhận</h2>
        <p v-if="orderError" class="alert-note" role="alert">{{ orderError }}</p>
        <GuestButton v-if="canSubmitOrder" class="control primary full" :disabled="sendingOrder || receiptLoading" @click="submitOrder">
          {{ sendingOrder ? 'Đang gửi đơn…' : 'Thử gửi lại' }}
        </GuestButton>
      </div>
      <template v-if="viewedOrder">
        <header class="receipt-heading">
          <span v-if="viewedOrder.orderId === confirmedOrderId" :key="confirmedOrderId" class="success-mark"
            :class="{ 'draw-check': playedConfirmation !== confirmedOrderId }" @animationend="playedConfirmation = confirmedOrderId">
            <GuestIcon name="check" />
          </span>
          <h1 tabindex="-1">{{ viewedOrder.orderId === confirmedOrderId ? 'Quán đã nhận đơn của bạn' : 'Đơn của bạn' }}</h1>
          <span class="code-label">{{ receipt ? (deliveryShopId ? 'Giao hàng mô phỏng' : tableLabel(receipt.tableLabel)) + ' · ' : '' }}Mã đơn</span>
          <strong class="order-code">#{{ viewedOrder.numberId }}</strong>
        </header>
        <p v-if="receiptLoading" class="panel" role="status">Đang cập nhật trạng thái đơn…</p>
        <template v-if="receipt">
          <GuestOrderProgress :status="receipt.preparationStatus" :label="receipt.preparation" />
          <div class="panel checkout">
            <h2 v-if="receiptItems.length">Món đã gọi</h2>
            <GuestOrderLines :image-for="imageFor" v-if="receiptItems.length" :items="receiptItems" :format-price="formatVndPrice" />
            <template v-if="deliveryShopId">
              <p>{{ receipt.address }}</p>
              <p class="amount-row"><span>Phí giao · {{ receipt.distanceMeters }} m</span><strong>{{ formatVndPrice(receipt.deliveryFee) }}</strong></p>
            </template>
            <template v-if="receipt.discount">
              <p class="amount-row"><span>Tiền món</span><strong>{{ formatVndPrice(receipt.subtotal) }}</strong></p>
              <p class="amount-row"><span>Giảm giá</span><strong>−{{ formatVndPrice(receipt.discount) }}</strong></p>
            </template>
            <div class="total-row"><span>Tổng tiền</span><strong>{{ formatVndPrice(receipt.total) }}</strong></div>
          </div>
          <div class="panel payment">
            <div class="payment-heading">
              <span class="message-icon"><GuestIcon name="wallet" /></span>
              <div><h2>Thanh toán</h2><p>{{ receipt.payment }}</p></div>
            </div>
            <p v-if="receipt.remaining">Còn lại <strong>{{ formatVndPrice(receipt.remaining) }}</strong>. Vui lòng thanh toán tại quầy.</p>
            <p v-if="receipt.refunded">Quán đã hoàn <strong>{{ formatVndPrice(receipt.refunded) }}</strong> cho đơn này.</p>
            <p v-if="receipt.canPay">{{ deliveryShopId ? 'Thanh toán tiền mặt khi nhận hàng.' : 'Thanh toán tiền mặt hoặc chuyển khoản tại quầy.' }}</p>
            <template v-if="!error && canPayByQr">
              <GuestButton v-if="!vietQr" class="control full" :disabled="vietQrLoading" @click="loadVietQr">
                <GuestIcon name="qr" />{{ vietQrLoading ? 'Đang lấy mã…' : vietQrError ? 'Lấy mã VietQR mới' : 'Xem mã VietQR' }}
              </GuestButton>
              <div v-else class="qr-details">
                <strong>{{ vietQr.simulated ? 'VietQR mô phỏng' : 'Quét mã bằng ứng dụng ngân hàng' }}</strong>
                <p v-if="vietQr.simulated">Vui lòng không chuyển tiền.</p>
                <strong>{{ formatVndPrice(vietQr.amount) }}</strong>
                <p>Mã tham chiếu {{ vietQr.reference }}</p>
                <image v-if="vietQr.image" class="vietqr-image" :src="vietQr.image" alt="Mã VietQR của đơn hàng" />
                <template v-if="!vietQr.simulated">
                  <a v-if="vietQr.image" class="control full" :href="vietQr.image" :download="'vietqr-don-' + receipt.numberId + '.png'">Lưu ảnh mã QR</a>
                  <p>Dùng điện thoại này để chuyển thì lưu ảnh rồi mở trong ứng dụng ngân hàng. Giữ nguyên số tiền và nội dung.</p>
                  <p v-if="vietQr.expiresAt">Mã dùng được đến {{ transferTime(vietQr.expiresAt) }}.</p>
                  <p role="status">Trang tự cập nhật khi quán nhận được tiền.</p>
                </template>
                <a v-if="vietQr.checkoutUrl" class="control full" :href="vietQr.checkoutUrl" target="_blank" rel="noopener noreferrer">Mở trang thanh toán payOS</a>
              </div>
              <p v-if="vietQrError" class="alert-note" role="alert">{{ vietQrError }}</p>
            </template>
          </div>
        </template>
        <p v-if="receiptError" class="alert-note" role="alert">{{ receiptError }}</p>
        <GuestButton class="control full" :disabled="receiptLoading || sendingOrder || vietQrLoading" @click="loadReceipt(viewedOrder)">
          <GuestIcon name="refresh" />{{ receiptError ? 'Thử tải lại' : 'Cập nhật trạng thái đơn' }}
        </GuestButton>
        <GuestButton v-if="receipt?.policyId" class="control full" @click="openPolicy(receipt.policyId)">
          <GuestIcon name="info" />Chính sách khi bạn đặt đơn
        </GuestButton>
      </template>
      <div v-if="otherReceipts.length" class="option-buttons previous-orders">
        <GuestButton v-for="entry in otherReceipts" :key="entry.orderId" class="control"
          :disabled="receiptLoading || sendingOrder || vietQrLoading" @click="loadReceipt(entry)">
          Xem đơn #{{ entry.numberId }}
        </GuestButton>
      </div>
    </section>

    <dialog ref="optionDialog" class="option-dialog" aria-labelledby="option-title"
      @cancel.prevent="closeProduct" @click.self="closeProduct">
      <div v-if="activeItem" class="option-sheet">
        <div class="sheet-handle" aria-hidden="true"></div>
        <header class="sheet-heading">
          <DrinkCup :src="activeItem.image" :name="activeItem.storeName" :size="76" />
          <div>
            <h2 id="option-title">{{ activeItem.storeName }}</h2>
            <p>{{ activeItem.displayPrice ? 'từ ' + activeItem.displayPrice : 'Hỏi giá tại quầy' }}</p>
          </div>
          <GuestButton class="control close" aria-label="Đóng tùy chọn" autofocus @click="closeProduct"><GuestIcon name="close" /></GuestButton>
        </header>
        <div class="sheet-body">
          <p v-if="productLoading" role="status">Đang tải tùy chọn của món…</p>
          <div v-else-if="productError" role="alert">
            <p class="alert-note">{{ productError }}</p>
            <GuestButton class="control" @click="openProduct(activeItem.id)">Thử lại</GuestButton>
          </div>
          <template v-else-if="product">
            <p v-if="activeItem.storeInfo" class="product-description">{{ activeItem.storeInfo }}</p>
            <fieldset v-for="(group, index) in groups" :key="group.id" class="option-group">
              <legend>{{ group.label }}</legend>
              <div :class="isTopping(group) ? 'topping-list' : 'option-buttons'">
                <GuestButton v-for="value in group.values" :key="value" class="control"
                  :class="[isTopping(group) ? 'topping' : 'chip', { selected: selections[index] === value }]"
                  :aria-pressed="selections[index] === value" @click="selectOption(index, value)">
                  <span v-if="isTopping(group)" class="radio-dot"></span>
                  <span>{{ value }}</span>
                  <span v-if="isTopping(group) && toppingPrice(index, value)" class="topping-price">{{ toppingPrice(index, value) }}</span>
                </GuestButton>
              </div>
            </fieldset>
            <label v-if="!deliveryShopId && canSubmitOrder" class="field">
              <span>Ghi chú <small>(không bắt buộc)</small></span>
              <input :model-value="optionNote ?? draftSelection?.note ?? ''" aria-label="Ghi chú cho món"
                placeholder="Ví dụ: Ít ngọt giúp mình" :maxlength="maxNoteLength"
                @update:model-value="optionNote = $event" />
              <small v-if="draftSelection">Ghi chú áp dụng cho các ly có cùng tùy chọn.</small>
            </label>
            <p v-if="!allSelected" class="selection-note">Chọn đủ tùy chọn để xem giá.</p>
            <p v-else-if="!remaining" class="alert-note">
              {{ cartFull ? 'Giỏ hàng đã đủ ' + maxCartLines + ' món khác nhau. Vui lòng gửi đơn này trước.' : 'Tùy chọn này đã hết hoặc bạn đã chọn đủ số ly còn lại.' }}
            </p>
          </template>
        </div>
        <footer v-if="product && allSelected && remaining" class="sheet-footer">
          <div class="quantity-row">
            <strong>Số lượng</strong>
            <div class="stepper">
              <GuestButton class="control" :disabled="quantity <= 1" aria-label="Giảm số lượng" @click="quantity--"><GuestIcon name="minus" /></GuestButton>
              <span aria-live="polite">{{ quantity }}</span>
              <GuestButton class="control" :disabled="quantity >= remaining" aria-label="Tăng số lượng" @click="quantity++"><GuestIcon name="plus" /></GuestButton>
            </div>
          </div>
          <GuestButton class="control accent full" @click="addSelection">
            {{ canSubmitOrder ? 'Thêm vào giỏ' : 'Lưu món' }}{{ selectedTotal ? ' · ' + selectedTotal : '' }}
          </GuestButton>
        </footer>
      </div>
    </dialog>
  </main>
</template>

<script setup>
import { computed, h, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { lineImage } from '@/utils/drinkImage.mjs'
import DrinkCup from '@/components/guest/DrinkCup.vue'
import GuestIcon from '@/components/guest/GuestIcon.vue'
import GuestOrderLines from '@/components/guest/GuestOrderLines.vue'
import GuestOrderProgress from '@/components/guest/GuestOrderProgress.vue'
import GuestPolicy from '@/components/guest/GuestPolicy.vue'
import { normalizeDrinkName } from '@/utils/drinkVisual.js'
import '@/static/style/shop-drink-tokens.css'
import { onLoad } from '@dcloudio/uni-app'
import { createGuestDelivery, createGuestDeliveryVietQr, createTableOrder, createTableOrderVietQr, getGuestDeliveryReceipt, getShop, getShopPolicy, getTableMenuProduct, getTableOrderReceipt, menuGoods, quoteGuestDelivery, quoteTableMenu, resolveTable } from '@/api/goods'
import { maxCartLines, mergeStoredOrders, orderRejection, quoteFailure, reconcileDelivery, remainingQuantity, repriceCart } from './cart.mjs'
import { closedByRejection, closedNotice, nextCheckDelay } from './ordering.mjs'
import { parsePolicy, policyId, policyRejection } from './policy.mjs'
import { reconcileQuote, vndAmount } from './quote.mjs'
import { getOptionGroups, resolveSelection } from './sku.mjs'
import { nextTransferCheck, parseTransfer, transferTime, withTimeout } from './vietqr.mjs'
import { compactReceiptLinks, compactReceipts, guestOrderingEnabled, hasReceiptIdentity, newOrderRequestId, parseReceipt, qrReceiptDigest } from './receipt.mjs'

// Use a native H5 button so keyboard activation and focus work in the dialog.
const GuestButton = {
  setup(_, { slots }) {
    return () => h('button', { type: 'button' }, slots.default?.())
  },
}

// UniApp đổi input và label trong template thành thành phần riêng, nên bấm vào chữ không đánh dấu được ô.
const GuestConsent = {
  props: { checked: Boolean, invalid: Boolean },
  emits: ['update'],
  setup(props, { slots, emit }) {
    return () => h('label', [
      h('input', { type: 'checkbox', checked: props.checked, 'aria-invalid': props.invalid || undefined,
        onChange: event => emit('update', event.target.checked) }),
      h('span', slots.default?.()),
    ])
  },
}

const publicRequest = { login: false, silent: true }
const receiptLinksKey = 'yshop:guest-order-links'
const maxNoteLength = 120
const deliveryEnabled = import.meta.env.VITE_GUEST_DELIVERY_ENABLED === 'true'
const deliveryShopId = ref(null)
const destinationId = ref('')
const deliveryDestinations = [
  { id: 'vn-pilot-in-range', label: 'Trong vùng giao' },
  { id: 'vn-pilot-boundary', label: 'Tại giới hạn giao' },
  { id: 'vn-pilot-outside', label: 'Ngoài vùng giao' },
  { id: 'vn-pilot-unavailable', label: 'Tuyến chưa có dữ liệu' },
]
const vndFormatter = new Intl.NumberFormat('vi-VN')
const shop = ref(null)
const table = ref('')
const categories = ref([])
const loading = ref(true)
const error = ref('')
const canRetry = ref(false)
const screen = ref('menu')
const activeCategory = ref(null)
const editingCart = ref(false)
const optionDialog = ref(null)
const optionNote = ref(null)
const playedConfirmation = ref(null)
const confirmedItems = new Map()
const activeId = ref(null)
const product = ref(null)
const productLoading = ref(false)
const productError = ref('')
const selections = ref([])
const quantity = ref(1)
const draft = ref([])
const quote = ref(null)
const quotePending = ref(false)
const quoteError = ref('')
const voucherEnabled = import.meta.env.VITE_GUEST_TABLE_VOUCHER_ENABLED === 'true'
const voucherCode = ref('')
const pendingOrder = ref(null)
const savedReceipts = ref([])
const sendingOrder = ref(false)
const receipt = ref(null)
const viewedOrder = ref(null)
const confirmedOrderId = ref(null)
const receiptEntry = ref(null)
const receiptLoading = ref(false)
const vietQrEnabled = import.meta.env.VITE_GUEST_VIETQR_ENABLED === 'true'
const vietQr = ref(null)
const vietQrLoading = ref(false)
const vietQrError = ref('')
let vietQrTimer
let vietQrStartedAt = 0
const canPayByQr = computed(() => !!receipt.value?.canPay && vndAmount(receipt.value.total) > 0 &&
  (receipt.value.transferQr === 'payos' || (vietQrEnabled && receipt.value.transferQr === 'simulated')))
const orderError = ref('')
// Quán đã công bố chính sách thì khách phải tự đánh dấu đồng ý cho từng đơn.
const shopPolicyId = ref(null)
const agreed = ref(false)
const agreeMissing = ref(false)
const policy = ref(null)
const policyError = ref('')
const policyWanted = ref(null)
let policyReturn = 'menu'
const receiptError = ref('')
const otherReceipts = computed(() => savedReceipts.value.filter(entry => entry.orderId !== viewedOrder.value?.orderId))
const cupCount = computed(() => draft.value.reduce((sum, line) => sum + line.quantity, 0))
const cartTotal = computed(() => {
  if (quote.value) return formatVndPrice(quote.value.total)
  if (draft.value.some(line => line.price == null)) return ''
  return formatVndPrice(draft.value.reduce((sum, line) => sum + line.price * line.quantity, 0))
})
const canSubmitOrder = computed(() => guestOrderingEnabled && !error.value && shop.value?.currency === 'VND')
// Quán ngoài giờ, nghỉ hoặc tạm ngừng: { message, reopensAt }, hoặc null khi đang nhận đơn.
const orderingClosed = ref(null)
// Đơn đang chờ rõ kết quả vẫn gửi lại được, vì máy chủ trả lại đơn cũ dù đã hết giờ.
const submitLocked = computed(() => canSubmitOrder.value && !pendingOrder.value && !!orderingClosed.value)
const showCartBar = computed(() => canSubmitOrder.value && draft.value.length > 0)
const orderLocation = computed(() => deliveryShopId.value ? 'Giao hàng mô phỏng' : tableLabel(table.value))
const menuItems = computed(() => categories.value
  .flatMap(category => category.goodsList))
const imageFor = line => lineImage(menuItems.value, line)
const activeItem = computed(() => menuItems.value.find(item => item.id === activeId.value))
const reviewItems = computed(() => (quote.value?.items ?? []).map(line => {
  const item = draft.value.find(item => item.key === line.key)
  return { ...line, productId: line.productId ?? item?.productId, options: item?.options ?? [] }
}))
// Có món đã hoàn thì theo máy chủ, vì món giữ từ lúc đặt không biết phần hoàn.
const receiptItems = computed(() => (receipt.value?.refunded && receipt.value.items.length ? receipt.value.items
  : confirmedItems.get(viewedOrder.value?.orderId) ?? receipt.value?.items ?? []))
const groups = computed(() => {
  if (!product.value) return []
  return getOptionGroups(product.value).map(group => group.label === 'Size' ? { ...group, label: 'Cỡ ly' } : group)
})
const allSelected = computed(() => selections.value.length === groups.value.length && selections.value.every(Boolean))
const selection = computed(() => product.value ? resolveSelection(product.value, groups.value, selections.value) : null)
const selectionKey = computed(() => selection.value ? JSON.stringify([activeId.value, selection.value.sku ?? '']) : '')
const draftSelection = computed(() => draft.value.find(line => line.key === selectionKey.value))
const cartFull = computed(() => !!selection.value && !draftSelection.value && draft.value.length >= maxCartLines)
const remaining = computed(() => cartFull.value ? 0
  : remainingQuantity(selection.value?.stock, draftSelection.value?.quantity ?? 0))
const selectedPrice = computed(() => shop.value?.currency === 'VND' ? vndAmount(selection.value?.price) : null)
const selectedTotal = computed(() => selectedPrice.value == null ? '' : formatVndPrice(selectedPrice.value * quantity.value))
let productRequest = 0
let quoteRequest = 0
let orderingTimer
let orderingRequest = 0
let rejectedWhileClosed = false
let confirmedTable
let token
let receiptDigest

onLoad((query) => {
  const qrToken = query?.token
  if (deliveryEnabled && !qrToken && typeof query?.deliveryShopId === 'string' &&
      /^[1-9][0-9]{0,9}$/.test(query.deliveryShopId) && Number(query.deliveryShopId) <= 2147483647) {
    deliveryShopId.value = Number(query.deliveryShopId)
    loadMenu()
    return
  }
  if (typeof qrToken !== 'string' || !/^[A-Za-z0-9_-]{43}$/.test(qrToken)) {
    error.value = qrToken
      ? 'Mã QR không hợp lệ. Vui lòng quét lại mã trên bàn.'
      : 'Vui lòng quét mã QR trên bàn để xem thực đơn và gọi món.'
    loading.value = false
    return
  }

  token = qrToken
  receiptDigest = qrReceiptDigest(token).catch(() => null)
  loadMenu()
})

function setOrdering(notice) {
  ++orderingRequest
  orderingClosed.value = notice
  if (!notice && rejectedWhileClosed) {
    rejectedWhileClosed = false
    orderError.value = ''
  }
  planOrderingCheck()
}

// Chỉ hẹn giờ hỏi lại khi quán đang không nhận đơn. Khi đang nhận thì hỏi lúc khách quay lại trang, lúc báo giá và lúc gửi đơn.
function planOrderingCheck() {
  clearTimeout(orderingTimer)
  if (orderingClosed.value && !document.hidden) {
    orderingTimer = setTimeout(checkOrdering, nextCheckDelay(orderingClosed.value))
  }
}

async function checkOrdering() {
  clearTimeout(orderingTimer)
  const shopId = shop.value?.id
  if (!shopId || document.hidden) return
  const request = ++orderingRequest
  try {
    const branch = await getShop(shopId, publicRequest)
    if (request !== orderingRequest) return
    if (Number(branch?.id) !== Number(shopId)) throw new Error('Invalid shop response')
    setOrdering(closedNotice(branch.ordering))
  } catch {
    if (request === orderingRequest) planOrderingCheck()
  }
}

onMounted(() => {
  document.addEventListener('visibilitychange', checkOrdering)
  document.addEventListener('visibilitychange', checkTransfer)
})
onUnmounted(() => {
  clearTimeout(vietQrTimer)
  document.removeEventListener('visibilitychange', checkTransfer)
  ++orderingRequest
  clearTimeout(orderingTimer)
  document.removeEventListener('visibilitychange', checkOrdering)
})

function formatVndPrice(value) {
  const amount = vndAmount(value)
  return amount == null ? '' : vndFormatter.format(amount) + ' ₫'
}

function tableLabel(label) {
  return /^Bàn(?:\s|$)/i.test(label) ? label : 'Bàn ' + label
}

function goToMenu() {
  screen.value = 'menu'
  void nextTick(() => {
    window.scrollTo(0, 0)
    document.getElementById('guest-menu-title')?.focus({ preventScroll: true })
  })
}

function setAgreed(value) {
  agreed.value = value
  agreeMissing.value = false
}

async function openPolicy(id) {
  if (screen.value !== 'policy') policyReturn = screen.value
  screen.value = 'policy'
  policyWanted.value = id
  policyError.value = ''
  if (policy.value?.id !== id) policy.value = null
  void nextTick(() => {
    window.scrollTo(0, 0)
    document.querySelector('#guest-policy h1')?.focus({ preventScroll: true })
  })
  if (policy.value) return
  try {
    const parsed = parsePolicy(await getShopPolicy(id, publicRequest), id)
    if (!parsed) throw new Error('Invalid policy response')
    if (policyWanted.value === id) policy.value = parsed
  } catch {
    if (policyWanted.value === id) policyError.value = 'Chưa tải được chính sách. Bạn có thể thử lại hoặc hỏi nhân viên.'
  }
}

function closePolicy() {
  if (policyReturn === 'menu') goToMenu()
  else scrollToSection(policyReturn === 'receipt' ? '#guest-orders' : quote.value && !editingCart.value ? '#guest-quote' : '#guest-cart')
}

/** Quán vừa công bố bản mới: bỏ dấu đồng ý cũ để khách xem lại. */
function setShopPolicy(id) {
  if (id === shopPolicyId.value) return
  shopPolicyId.value = id
  setAgreed(false)
}

async function reloadShopPolicy() {
  try {
    const branch = await getShop(shop.value.id, publicRequest)
    if (Number(branch?.id) === Number(shop.value.id)) setShopPolicy(policyId(branch.policyId))
  } catch {
    // Máy chủ vẫn từ chối đơn dùng bản cũ, và lần gửi sau sẽ tải lại.
  }
}

function openOrders() {
  scrollToSection('#guest-orders')
}

function showCategory(index) {
  const atStickyBar = document.querySelector('.category-nav')?.getBoundingClientRect().top <= 0
  activeCategory.value = index
  if (atStickyBar) {
    void nextTick(() => {
      document.getElementById('guest-category-' + (index ?? 0))?.scrollIntoView({ block: 'start' })
    })
  }
}

function scrollToSection(selector) {
  if (selector === '#guest-quote') editingCart.value = false
  if (selector === '#guest-cart' || selector === '#guest-order-error') editingCart.value = true
  screen.value = selector === '#guest-orders' ? 'receipt' : 'cart'
  void nextTick(() => {
    const section = document.querySelector(selector)
    if (selector === '#guest-order-error') {
      section?.scrollIntoView({ block: 'nearest' })
      section?.focus({ preventScroll: true })
    } else {
      window.scrollTo(0, 0)
      section?.querySelector('[tabindex="-1"]')?.focus({ preventScroll: true })
    }
  })
}

watch(activeId, (id) => {
  const dialog = optionDialog.value
  // iOS dưới 15.4 chưa có <dialog>: bật tắt thuộc tính open, bảng chọn vẫn hiện nhờ CSS.
  if (typeof dialog.showModal !== 'function') {
    dialog.classList.add('no-modal')
    dialog.toggleAttribute('open', id !== null)
    return
  }
  if (id !== null && !dialog.open) dialog.showModal()
  if (id === null && dialog.open) dialog.close()
}, { flush: 'post' })

function isTopping(group) {
  return /^(topping|mon them|do them)\b/.test(normalizeDrinkName(group.label))
}

function toppingPrice(index, value) {
  const base = groups.value[index].values.find(option => /^khong(?:\s|$)/.test(normalizeDrinkName(option)))
  if (!base || value === base || shop.value.currency !== 'VND') return ''
  const priceFor = (option) => {
    const choices = [...selections.value]
    choices[index] = option
    return vndAmount(resolveSelection(product.value, groups.value, choices)?.price)
  }
  const basePrice = priceFor(base)
  const price = priceFor(value)
  if (basePrice == null || price == null || price <= basePrice) return ''
  return '+' + formatVndPrice(price - basePrice)
}

async function openProduct(id) {
  const request = ++productRequest
  if (activeId.value !== id) optionNote.value = null
  activeId.value = id
  product.value = null
  productError.value = ''
  productLoading.value = true
  try {
    const detail = await getTableMenuProduct(id, publicRequest)
    if (request !== productRequest) return
    if (Number(detail?.id) !== Number(id)) throw new Error('Invalid product response')
    product.value = detail
    selections.value = groups.value.map(() => '')
    quantity.value = 1
  } catch {
    if (request === productRequest) productError.value = 'Không tải được tùy chọn của món.'
  } finally {
    if (request === productRequest) productLoading.value = false
  }
}

function closeProduct() {
  ++productRequest
  activeId.value = null
}

function selectOption(index, value) {
  selections.value[index] = value
  quantity.value = 1
}

function addSelection() {
  if (pendingOrder.value || !selection.value || quantity.value < 1 || quantity.value > remaining.value) return
  clearQuote()
  const existing = draft.value.find(line => line.key === selectionKey.value)
  if (existing) {
    existing.quantity += quantity.value
    if (optionNote.value !== null) existing.note = optionNote.value
  } else {
    draft.value.push({
      key: selectionKey.value,
      productId: activeId.value,
      sku: selection.value.sku,
      name: product.value.storeName,
      options: groups.value.map((group, index) => group.label + ': ' + selections.value[index]),
      price: selectedPrice.value,
      quantity: quantity.value,
      note: optionNote.value ?? '',
    })
  }
  closeProduct()
}

function removeLine(key) {
  if (pendingOrder.value) return
  clearQuote()
  draft.value = draft.value.filter(line => line.key !== key)
}

function clearQuote() {
  ++quoteRequest
  quote.value = null
  quoteError.value = ''
  quotePending.value = false
}

function selectDestination(id) {
  if (pendingOrder.value) return
  destinationId.value = id
  clearQuote()
}

watch(voucherCode, clearQuote, { flush: 'sync' })

function draftOrderItems() {
  return draft.value.map(({ productId, sku, quantity, note }) => {
    const text = !deliveryShopId.value ? note.trim() : ''
    return { productId, sku: sku ?? '', quantity, ...(text ? { note: text } : {}) }
  })
}

async function loadQuote() {
  if (quotePending.value || pendingOrder.value || (!deliveryShopId.value && !confirmedTable?.id) || shop.value?.currency !== 'VND' || !draft.value.length) return
  clearQuote()
  const request = quoteRequest
  const items = draftOrderItems()
  if (items.some(({ note }) => note && (note.length > maxNoteLength || /[\x00-\x1f\x7f-\x9f]/.test(note)))) {
    quoteError.value = 'Ghi chú chỉ dùng văn bản một dòng, tối đa 120 ký tự.'
    return
  }
  const code = voucherEnabled && !deliveryShopId.value && canSubmitOrder.value
    ? voucherCode.value.trim().toUpperCase() : ''
  if (code && !/^[A-Z0-9][A-Z0-9_-]{0,31}$/.test(code)) {
    quoteError.value = 'Mã giảm giá chỉ dùng chữ cái, số, dấu gạch ngang hoặc gạch dưới.'
    return
  }
  quotePending.value = true
  orderError.value = ''
  try {
    if (deliveryShopId.value) {
      const destination = destinationId.value
      const result = await quoteGuestDelivery({ shopId: deliveryShopId.value, destinationId: destination, items }, publicRequest)
      if (request !== quoteRequest) return
      const confirmed = reconcileDelivery(result, deliveryShopId.value, destination, items)
      if (!confirmed) throw new Error('Invalid delivery quote')
      setOrdering(closedNotice(result.ordering))
      draft.value = repriceCart(draft.value, confirmed.items)
      if (confirmed.subtotal < confirmed.minimum) {
        quoteError.value = 'Đơn giao hàng tối thiểu ' + formatVndPrice(confirmed.minimum) + '.'
        return
      }
      quote.value = confirmed
      return
    }
    const result = await quoteTableMenu({ token, items, ...(code ? { voucherCode: code } : {}) }, publicRequest)
    if (request !== quoteRequest) return
    const confirmed = reconcileQuote(result, confirmedTable, items, Boolean(code))
    if (!confirmed) throw new Error('Invalid quote response')
    setOrdering(closedNotice(result.ordering))
    draft.value = repriceCart(draft.value, confirmed.items)
    quote.value = { ...confirmed, ...(code ? { voucherCode: code } : {}) }
  } catch (failure) {
    if (request === quoteRequest) {
      const code = Number(failure?.data?.code ?? failure?.status)
      const known = quoteFailure(failure)
      if (known) {
        quoteError.value = known
        return
      }
      if (deliveryShopId.value) {
        quoteError.value = code === 409 ? 'Điểm giao nằm ngoài vùng phục vụ.' : 'Không lấy được phí giao hàng. Vui lòng thử lại.'
        return
      }
      quoteError.value = code === 404
        ? 'Mã QR này không còn dùng được. Vui lòng hỏi nhân viên.'
        : 'Không lấy được báo giá. Vui lòng kiểm tra lại món hoặc hỏi nhân viên.'
    }
  } finally {
    if (request === quoteRequest) {
      quotePending.value = false
      if (quote.value) scrollToSection('#guest-quote')
    }
  }
}

function orderStorageKey() {
  return deliveryShopId.value
    ? 'yshop:guest-delivery:' + deliveryShopId.value
    : 'yshop:guest-orders:' + confirmedTable.shopId + ':' + confirmedTable.id
}

function storeOrders(nextPending, receipts, ownRequestId = pendingOrder.value?.requestId) {
  const key = orderStorageKey()
  const merged = mergeStoredOrders(uni.getStorageSync(key), nextPending, receipts, ownRequestId)
  const nextReceipts = compactReceipts(merged.receipts)
  uni.setStorageSync(key, { pending: merged.pending, receipts: nextReceipts })
  pendingOrder.value = nextPending
  savedReceipts.value = nextReceipts
  if (receiptDigest && nextReceipts.length) {
    const at = Math.max(...nextReceipts.map(entry => entry.at))
    void rememberReceiptLink(key, at)
  }
}

async function rememberReceiptLink(key, at) {
  try {
    const digest = await receiptDigest
    if (!digest) return
    const links = compactReceiptLinks(uni.getStorageSync(receiptLinksKey))
    uni.setStorageSync(receiptLinksKey, compactReceiptLinks([{ digest, key, at },
      ...links.filter(link => link.digest !== digest)]))
  } catch {
    // The primary receipt was already saved. The shortcut is optional.
  }
}

async function restoreUnavailableReceipts() {
  try {
    const digest = await receiptDigest
    if (!digest) return
    const link = compactReceiptLinks(uni.getStorageSync(receiptLinksKey)).find(entry => entry.digest === digest)
    if (!link) return
    savedReceipts.value = compactReceipts(uni.getStorageSync(link.key)?.receipts)
    if (savedReceipts.value.length) void loadReceipt(savedReceipts.value[0])
  } catch {
    // Leave the QR error visible when this device has no usable receipt.
  }
}

async function restoreOrders() {
  try {
    const data = uni.getStorageSync(orderStorageKey())
    const pending = data?.pending
    const age = Date.now() - pending?.at
    const recent = age >= 0 && age < 7 * 24 * 60 * 60 * 1000
    storeOrders(recent ? pending : null, compactReceipts(data?.receipts), pending?.requestId)
  } catch {
    return
  }
  if (savedReceipts.value.length) await loadReceipt(savedReceipts.value[0])
}

async function submitOrder() {
  if (!canSubmitOrder.value || submitLocked.value || sendingOrder.value || receiptLoading.value || (!deliveryShopId.value && !confirmedTable?.id)) return
  orderError.value = ''
  rejectedWhileClosed = false
  if (!pendingOrder.value) {
    if (!quote.value || !draft.value.length) return
    if (shopPolicyId.value && !agreed.value) {
      agreeMissing.value = true
      return
    }
    try {
      storeOrders({
        requestId: newOrderRequestId(),
        expectedTotal: String(quote.value.total),
        ...(shopPolicyId.value ? { policyId: shopPolicyId.value } : {}),
        ...(deliveryShopId.value ? { destinationId: destinationId.value } : {}),
        ...(quote.value.voucherCode ? { voucherCode: quote.value.voucherCode } : {}),
        at: Date.now(),
        items: draftOrderItems(),
      }, savedReceipts.value)
    } catch {
      orderError.value = 'Không lưu được mã gửi đơn trên trình duyệt. Vui lòng gọi nhân viên.'
      return
    }
  }

  const { requestId, expectedTotal, items, voucherCode: quotedVoucher, policyId: agreedPolicy, uncertain } = pendingOrder.value
  const consent = agreedPolicy ? { policyId: agreedPolicy } : {}
  sendingOrder.value = true
  try {
    const result = deliveryShopId.value
      ? await createGuestDelivery({ shopId: deliveryShopId.value, destinationId: pendingOrder.value.destinationId, requestId, expectedTotal, items, ...consent }, publicRequest)
      : await createTableOrder({ token, requestId, expectedTotal, items, ...consent,
          ...(quotedVoucher ? { voucherCode: quotedVoucher } : {}) }, publicRequest)
    if (!hasReceiptIdentity(result) || String(result.total) !== expectedTotal) throw new Error('Invalid order response')
    const entry = { requestId, orderId: result.orderId, numberId: result.numberId, at: Date.now() }
    storeOrders(null, compactReceipts([entry, ...savedReceipts.value.filter(saved => saved.orderId !== entry.orderId)]))
    if (quote.value) confirmedItems.set(result.orderId, reviewItems.value)
    draft.value = []
    voucherCode.value = ''
    setAgreed(false)
    clearQuote()
    confirmedOrderId.value = result.orderId
    scrollToSection('#guest-orders')
    await loadReceipt(entry)
  } catch (failure) {
    const rejection = orderRejection(failure, uncertain)
    const closed = closedByRejection(failure)
    if (closed) {
      setOrdering(closed)
      rejectedWhileClosed = true
    }
    if (policyRejection(failure)) await reloadShopPolicy()
    try {
      storeOrders(rejection ? null : { ...pendingOrder.value, uncertain: true }, savedReceipts.value)
      if (rejection) clearQuote()
      orderError.value = rejection ?? 'Chưa xác nhận được đơn. Bạn có thể thử gửi lại hoặc hỏi nhân viên.'
    } catch {
      orderError.value = 'Không cập nhật được yêu cầu đã lưu. Vui lòng gọi nhân viên.'
    }
    if (pendingOrder.value) scrollToSection('#guest-orders')
    else if (draft.value.length) scrollToSection('#guest-order-error')
    else goToMenu()
  } finally {
    sendingOrder.value = false
  }
}

async function fetchReceipt({ requestId, orderId }) {
  const response = deliveryShopId.value
    ? await getGuestDeliveryReceipt({ requestId, orderId }, publicRequest)
    : await getTableOrderReceipt({ requestId, orderId }, publicRequest)
  if (deliveryShopId.value && (typeof response?.address !== 'string' || !response.address.trim() ||
      vndAmount(response.deliveryFee) == null || !Number.isSafeInteger(response.distanceMeters) ||
      response.distanceMeters < 0)) throw new Error('Invalid delivery receipt')
  const parsed = parseReceipt(deliveryShopId.value && response
    ? { ...response, tableLabel: response.address, subtotal: response.total, transferQr: 'simulated' }
    : response, orderId)
  if (!parsed) throw new Error('Invalid receipt')
  return deliveryShopId.value
    ? { ...parsed, address: response.address, deliveryFee: response.deliveryFee, distanceMeters: response.distanceMeters }
    : parsed
}

function stopTransferCheck() {
  clearTimeout(vietQrTimer)
}

function planTransferCheck() {
  clearTimeout(vietQrTimer)
  const wait = nextTransferCheck(vietQr.value, vietQrStartedAt)
  if (wait === null) {
    if (vietQr.value && !vietQr.value.simulated) {
      vietQr.value = null
      vietQrError.value = 'Mã VietQR đã hết hạn. Chưa chuyển thì lấy mã mới. Đã chuyển rồi thì bấm Cập nhật trạng thái đơn hoặc hỏi nhân viên, đừng chuyển lại.'
    }
    return
  }
  if (!document.hidden) vietQrTimer = setTimeout(checkTransfer, wait)
}

/** Hỏi lại trạng thái trong lúc mã đang mở. Lỗi mạng thì giữ nguyên mã và thử lại lượt sau. */
async function checkTransfer() {
  clearTimeout(vietQrTimer)
  const entry = receiptEntry.value
  const shown = vietQr.value
  if (!entry || !shown || shown.simulated || document.hidden || receiptLoading.value) return
  try {
    const latest = await withTimeout(fetchReceipt(entry))
    if (receiptEntry.value !== entry || vietQr.value !== shown) return
    receipt.value = latest
    if (!latest.canPay) {
      vietQr.value = null
      stopTransferCheck()
      return
    }
  } catch {
    if (receiptEntry.value !== entry || vietQr.value !== shown) return
  }
  planTransferCheck()
}

async function loadReceipt(entry) {
  if (receiptLoading.value) return
  const { requestId, orderId } = entry
  viewedOrder.value = entry
  stopTransferCheck()
  receiptLoading.value = true
  receipt.value = null
  receiptEntry.value = null
  vietQr.value = null
  vietQrError.value = ''
  receiptError.value = ''
  try {
    receipt.value = await fetchReceipt(entry)
    receiptEntry.value = { requestId, orderId }
  } catch {
    receiptError.value = 'Chưa tải được trạng thái đơn. Bạn có thể thử lại.'
  } finally {
    receiptLoading.value = false
  }
}

async function loadVietQr() {
  const entry = receiptEntry.value
  if (!entry || !canPayByQr.value || vietQrLoading.value) return
  const total = vndAmount(receipt.value.total)
  if (!total) return
  vietQrLoading.value = true
  vietQrError.value = ''
  try {
    const data = deliveryShopId.value
      ? await createGuestDeliveryVietQr(entry, publicRequest)
      : await createTableOrderVietQr(entry, publicRequest)
    const transfer = parseTransfer(data, total)
    if (!transfer) throw new Error('Invalid VietQR response')
    let image = ''
    if (transfer.qrText) {
      const { default: QRCode } = await import('qrcode')
      image = await QRCode.toDataURL(transfer.qrText, { width: 384, margin: 4 })
    }
    if (receiptEntry.value !== entry) return
    vietQr.value = { ...transfer, image }
    vietQrStartedAt = Date.now()
    planTransferCheck()
  } catch (failure) {
    if (receiptEntry.value !== entry) return
    vietQrError.value = 'Chưa lấy được mã VietQR. Bạn có thể thử lại hoặc trả tại quầy.'
    // Đơn vừa được thu hoặc hủy ở quầy: đọc lại để khách thấy đúng trạng thái.
    if (Number(failure?.data?.code) === 409) {
      const latest = await fetchReceipt(entry).catch(() => null)
      if (latest && receiptEntry.value === entry) receipt.value = latest
    }
  } finally {
    vietQrLoading.value = false
  }
}

async function loadMenu() {
  loading.value = true
  activeCategory.value = null
  error.value = ''
  canRetry.value = false

  try {
    const resolved = deliveryShopId.value
      ? null
      : await resolveTable(token, publicRequest)
    const shopId = deliveryShopId.value || Number(resolved?.shopId)
    const tableId = Number(resolved?.tableId)
    if (!Number.isSafeInteger(shopId) || shopId <= 0 || shopId > 2147483647 ||
        (!deliveryShopId.value && (!Number.isSafeInteger(tableId) || tableId <= 0 ||
        typeof resolved?.label !== 'string' || !resolved.label.trim()))) {
      throw new Error('Invalid table response')
    }
    const branch = await getShop(shopId, publicRequest)
    if (Number(branch?.id) !== shopId || !branch.name) {
      error.value = 'Không tìm thấy chi nhánh. Vui lòng hỏi nhân viên.'
      canRetry.value = true
      return
    }
    const menu = await menuGoods({ shopId }, publicRequest)
    if (!Array.isArray(menu)) throw new Error('Invalid menu response')
    shop.value = branch
    setShopPolicy(policyId(branch.policyId))
    setOrdering(closedNotice(branch.ordering))
    confirmedTable = deliveryShopId.value ? null : { id: tableId, shopId }
    table.value = resolved?.label || ''
    categories.value = menu
      .filter(category => category.goodsList?.length > 0)
      .map(category => ({
        ...category,
        goodsList: category.goodsList.map(item => ({
          ...item,
          displayPrice: branch.currency === 'VND' ? formatVndPrice(item.price) : '',
        })),
      }))
    void restoreOrders()
  } catch (failure) {
    const unavailable = Number(failure?.data?.code ?? failure?.status) === 404
    error.value = unavailable
      ? (deliveryShopId.value ? 'Chi nhánh này chưa có thực đơn giao hàng.' : 'Mã QR này không còn dùng được. Vui lòng hỏi nhân viên.')
      : 'Không tải được thực đơn. Vui lòng thử lại.'
    canRetry.value = !unavailable
    await restoreUnavailableReceipts()
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>

.table-menu {
  max-width: 680px;
  min-height: 100vh;
  margin-inline: auto;
  background: var(--sd-bg);
  color: var(--sd-ink);
  font: var(--sd-fs-body)/1.45 var(--sd-font);
  font-variant-numeric: tabular-nums;
  overflow-wrap: anywhere;
}
.table-menu :is(h1, h2, h3, p, fieldset) { margin: 0; }
.table-menu h1 { font-size: var(--sd-fs-h1); font-weight: var(--sd-fw-bold); line-height: 1.12; }
.table-menu h2 { font-size: var(--sd-fs-h2); font-weight: var(--sd-fw-bold); line-height: 1.2; }
.table-menu h3 { font-size: var(--sd-fs-body); font-weight: var(--sd-fw-semi); line-height: 1.25; }
.table-menu small { font-size: var(--sd-fs-caption); font-weight: normal; }
.table-menu :is(button, uni-button, input, uni-input, a):focus-visible,
.table-menu uni-input:focus-within { outline: 2px solid var(--sd-brand); outline-offset: 2px; }

.menu-header {
  padding: var(--sd-s5) var(--sd-s5) var(--sd-s6);
  border-radius: 0 0 var(--sd-r-lg) var(--sd-r-lg);
  background: var(--sd-brand);
  color: var(--sd-surface);
}
.brand-row { display: flex; align-items: center; gap: var(--sd-s2); margin-bottom: var(--sd-s4); font-size: var(--sd-fs-small); font-weight: var(--sd-fw-semi); }
.brand-mark { display: grid; width: 32px; height: 32px; place-items: center; border: 1px solid var(--sd-brand-soft); border-radius: var(--sd-r-sm); }
.menu-header h1 { font-size: clamp(28px, 8.2vw, 40px); letter-spacing: -.035em; }
.menu-header p { margin-top: var(--sd-s2); color: var(--sd-brand-soft); font-size: var(--sd-fs-small); }
.table-chip { display: inline-flex; align-items: center; gap: var(--sd-s1); margin-left: auto; padding: var(--sd-s2) var(--sd-s3); border-radius: var(--sd-r-pill); background: var(--sd-surface); color: var(--sd-brand); }
.table-chip svg { width: 16px; height: 16px; }

.menu-content { padding-bottom: var(--sd-s6); }
.has-cart { padding-bottom: calc(96px + env(safe-area-inset-bottom, 0px)); }
.category-nav {
  position: sticky;
  z-index: 2;
  top: 0;
  display: flex;
  gap: var(--sd-s2);
  padding: var(--sd-s3) var(--sd-s4);
  overflow-x: auto;
  background: var(--sd-bg);
  scrollbar-width: none;
}
.category-nav::-webkit-scrollbar { display: none; }
.category-nav .chip { flex: none; white-space: nowrap; }
.menu-category { padding: var(--sd-s1) var(--sd-s4) var(--sd-s4); scroll-margin-top: 72px; }
.menu-category + .menu-category { padding-top: var(--sd-s3); }
.category-heading, .panel-heading, .amount-row, .total-row, .quantity-row { display: flex; align-items: center; justify-content: space-between; gap: var(--sd-s3); }
.category-heading { margin-bottom: var(--sd-s3); }
.category-heading span { color: var(--sd-ink-2); font-size: var(--sd-fs-caption); }
.drink-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--sd-s3); }
.drink-card { position: relative; display: flex; flex-direction: column; padding: var(--sd-s2); border-radius: var(--sd-r-md); background: var(--sd-surface); box-shadow: var(--sd-shadow-1); }
.drink-details { padding: var(--sd-s3) var(--sd-s1) var(--sd-s1); }
.drink-details span { display: block; padding-right: 32px; margin-top: var(--sd-s1); min-height: 26px; color: var(--sd-brand-strong); font-size: var(--sd-fs-small); font-weight: var(--sd-fw-semi); }
.drink-action {
  position: absolute;
  right: var(--sd-s1);
  bottom: var(--sd-s1);
  display: grid;
  width: 44px;
  min-height: 44px;
  margin: 0;
  padding: 0;
  place-items: center;
  border: 0;
  border-radius: var(--sd-r-pill);
  background: none;
}
.drink-action span { display: grid; width: 36px; height: 36px; place-items: center; border-radius: inherit; background: var(--sd-brand); color: var(--sd-surface); }
.drink-action:active span { background: var(--sd-brand-strong); }
.table-menu :is(.control, .drink-action)::after { border: 0; }
.table-menu :is(.control, .drink-action)[disabled] { opacity: .55; cursor: default; }

.control {
  box-sizing: border-box;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: var(--sd-s2);
  min-width: 44px;
  min-height: 44px;
  margin: 0;
  padding: var(--sd-s2) var(--sd-s3);
  border: 1px solid var(--sd-line);
  border-radius: var(--sd-r-sm);
  background: var(--sd-surface);
  color: var(--sd-ink);
  font: inherit;
  font-size: var(--sd-fs-small);
  font-weight: var(--sd-fw-semi);
  line-height: 1.2;
  text-align: center;
  text-decoration: none;
  cursor: pointer;
}
.control:active { border-color: var(--sd-brand); }
.control.primary, .control.accent { min-height: 48px; font-size: var(--sd-fs-body); }
.control.primary { border-color: var(--sd-brand); background: var(--sd-brand); color: var(--sd-surface); }
.control.primary:active { background: var(--sd-brand-strong); }
.control.accent { border-color: var(--sd-accent); background: var(--sd-accent); color: var(--sd-ink); }
.control.accent:active { border-color: var(--sd-accent-strong); background: var(--sd-accent-strong); }
.control.full { display: flex; width: 100%; }
.control.chip { border-radius: var(--sd-r-pill); padding-inline: var(--sd-s4); }
.control.selected { border-color: var(--sd-brand); background: var(--sd-brand-soft); color: var(--sd-brand-strong); }
.control.back { background: none; border-color: transparent; padding-left: 0; color: var(--sd-brand-strong); }

.order-term { align-items: baseline; font-size: var(--sd-fs-small); }
.order-term span { flex: none; }
.order-term strong { text-align: right; }
.consent { display: grid; gap: var(--sd-s2); padding: var(--sd-s3); border-radius: var(--sd-r-md); background: var(--sd-bg); font-size: var(--sd-fs-small); }
.consent-label { display: flex; align-items: flex-start; gap: var(--sd-s3); min-height: 44px; }
/* Chọn theo thuộc tính, vì UniApp đổi selector input thành uni-input. */
.consent-label :deep([type='checkbox']) { flex: none; width: 24px; height: 24px; margin: 0; accent-color: var(--sd-brand); }
.consent .control { justify-self: start; }
.counter-notice { display: flex; align-items: flex-start; gap: var(--sd-s3); padding: var(--sd-s3); border-radius: var(--sd-r-md); background: var(--sd-brand-soft); color: var(--sd-brand-strong); font-size: var(--sd-fs-small); }
.menu-content > .counter-notice { margin: var(--sd-s4) var(--sd-s4) 0; }
.counter-notice p { margin-top: var(--sd-s1); }
.counter-notice.closed { background: var(--sd-danger-soft); color: var(--sd-ink); }
.table-menu .cart-closed { margin-bottom: var(--sd-s3); }
.counter-notice svg { flex: none; }
.menu-links { display: flex; flex-wrap: wrap; gap: var(--sd-s2); padding: var(--sd-s3) var(--sd-s4) 0; }

.cart-bar {
  position: fixed;
  z-index: 3;
  inset: auto 0 0;
  box-sizing: border-box;
  max-width: 680px;
  margin-inline: auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--sd-s2);
  padding: var(--sd-s3) var(--sd-s4) calc(var(--sd-s3) + env(safe-area-inset-bottom, 0px));
  border-radius: var(--sd-r-lg) var(--sd-r-lg) 0 0;
  background: var(--sd-ink);
  color: var(--sd-surface);
  box-shadow: var(--sd-shadow-bar);
}
.cart-bar .control { border-radius: var(--sd-r-pill); font-size: var(--sd-fs-small); }
.cart-bar .control:focus-visible { outline-color: var(--sd-surface); }
.cart-summary { display: flex; align-items: center; gap: var(--sd-s2); }
.cart-summary p { color: var(--sd-line); font-size: var(--sd-fs-caption); }
.cart-summary strong { font-size: clamp(20px, 6.5vw, 32px); line-height: 1.05; }
.cup-count { flex: none; display: grid; width: 36px; height: 36px; place-items: center; border-radius: var(--sd-r-pill); background: var(--sd-accent); color: var(--sd-ink); font-weight: var(--sd-fw-bold); animation: count-bump var(--sd-dur) var(--sd-ease); }
@keyframes count-bump { 50% { transform: scale(1.13); } }

.step-page { padding: var(--sd-s3) var(--sd-s4) calc(var(--sd-s6) + env(safe-area-inset-bottom, 0px)); }
.step-heading { display: grid; gap: var(--sd-s2); padding-block: var(--sd-s4); }
.step-heading p, .line-info p, .payment p, .panel p { color: var(--sd-ink-2); font-size: var(--sd-fs-small); }
.panel {
  padding: var(--sd-s4);
  margin-bottom: var(--sd-s3);
  border-radius: var(--sd-r-md);
  background: var(--sd-surface);
  box-shadow: var(--sd-shadow-1);
}
.panel-heading { padding-bottom: var(--sd-s1); }
.line { display: flex; gap: var(--sd-s3); align-items: flex-start; }
.line-info { min-width: 0; flex: 1; }
.line-info p { margin-top: var(--sd-s1); }
.line-info strong { display: block; margin-top: var(--sd-s1); color: var(--sd-brand-strong); font-size: var(--sd-fs-small); }
.editable-line { display: grid; gap: var(--sd-s3); }
.editable-line + .editable-line { padding-top: var(--sd-s4); margin-top: var(--sd-s4); border-top: 1px solid var(--sd-line); }
.control.remove, .control.close { flex: none; padding: 0; border-radius: var(--sd-r-pill); }
.field { display: grid; gap: var(--sd-s2); font-size: var(--sd-fs-small); font-weight: var(--sd-fw-semi); }
.field :is(input, uni-input) {
  box-sizing: border-box;
  width: 100%;
  min-height: 44px;
  padding-inline: var(--sd-s3);
  border: 1px solid var(--sd-muted);
  border-radius: var(--sd-r-sm);
  background: var(--sd-surface);
  color: var(--sd-ink);
  font: var(--sd-fs-body)/1.3 var(--sd-font);
}
.field :deep(.uni-input-placeholder) { color: var(--sd-ink-2); }
.field small { color: var(--sd-ink-2); }
.checkout { display: grid; gap: var(--sd-s2); }
.total-row { min-height: 44px; }
.total-row span { font-weight: var(--sd-fw-semi); }
.total-row strong { color: var(--sd-brand-strong); font-size: clamp(26px, 8.2vw, 36px); line-height: 1.1; }
.pending-order { display: grid; gap: var(--sd-s3); }
.receipt-heading {
  display: grid;
  justify-items: center;
  gap: var(--sd-s2);
  padding: var(--sd-s1) var(--sd-s4) var(--sd-s4);
  text-align: center;
}
.receipt-heading h1 { max-width: 290px; font-size: var(--sd-fs-h2); }
.success-mark { display: grid; width: 52px; height: 52px; margin-bottom: var(--sd-s1); place-items: center; border-radius: var(--sd-r-pill); background: var(--sd-brand-soft); color: var(--sd-brand); }
.success-mark :deep(svg) { width: 32px; height: 32px; }
.success-mark :deep(path) { stroke-dasharray: 1; stroke-dashoffset: 0; }
.draw-check :deep(path) { animation: draw-check var(--sd-dur) var(--sd-ease) both; }
@keyframes draw-check { from { stroke-dashoffset: 1; } }
.code-label { color: var(--sd-ink-2); font-size: var(--sd-fs-caption); }
.order-code { font-size: var(--sd-fs-display); line-height: 1; letter-spacing: -.035em; color: var(--sd-brand-strong); }
.payment { display: grid; gap: var(--sd-s2); }
.payment-heading { display: flex; gap: var(--sd-s3); align-items: center; }
.qr-details { display: grid; gap: var(--sd-s1); padding: var(--sd-s3); border-radius: var(--sd-r-sm); background: var(--sd-brand-soft); }
.vietqr-image { width: 192px; height: 192px; max-width: 100%; }
.previous-orders { margin-top: var(--sd-s3); }

.loading-state { padding: var(--sd-s4); }
.loading-state p { margin-bottom: var(--sd-s4); color: var(--sd-ink-2); }
.skeleton-tile { aspect-ratio: 1; border-radius: var(--sd-r-md); background: var(--sd-line); }
.skeleton span { width: 70%; height: 12px; margin: var(--sd-s3) var(--sd-s1) 0; border-radius: var(--sd-r-pill); background: var(--sd-line); }
.skeleton span:last-child { width: 44%; margin: var(--sd-s2) var(--sd-s1) var(--sd-s2); }
.message-panel {
  display: grid;
  justify-items: center;
  gap: var(--sd-s3);
  margin: var(--sd-s5) var(--sd-s4);
  padding: var(--sd-s8) var(--sd-s5);
  border-radius: var(--sd-r-lg);
  background: var(--sd-surface);
  box-shadow: var(--sd-shadow-1);
  text-align: center;
}
.message-panel p { color: var(--sd-ink-2); }
.message-icon { display: grid; width: 44px; height: 44px; place-items: center; border-radius: var(--sd-r-pill); background: var(--sd-brand-soft); color: var(--sd-brand-strong); }
.message-icon.danger { background: var(--sd-danger-soft); color: var(--sd-ink); }
.message-icon.danger svg { stroke: var(--sd-danger); }
.empty-cup { opacity: .3; }
.table-menu .alert-note { padding: var(--sd-s3); border-radius: var(--sd-r-sm); background: var(--sd-danger-soft); color: var(--sd-ink); font-size: var(--sd-fs-small); }

.option-dialog {
  position: fixed;
  inset: auto 0 0;
  width: 100%;
  max-width: 680px;
  max-height: min(94vh, 94dvh);
  margin: 0 auto;
  padding: 0;
  overflow: visible;
  border: 0;
  border-radius: var(--sd-r-lg) var(--sd-r-lg) 0 0;
  background: none;
  color: var(--sd-ink);
}
.option-dialog[open] { animation: sheet-up var(--sd-dur) var(--sd-ease) both; }
.option-dialog::backdrop { background: color-mix(in srgb, var(--sd-ink) 55%, transparent); }
.option-dialog.no-modal[open] { z-index: 10; box-shadow: 0 0 0 100vmax rgba(0, 0, 0, 0.55); }
:global(body:has(.option-dialog[open])) { overflow: hidden; }
@keyframes sheet-up { from { transform: translateY(100%); } }
.option-sheet {
  display: flex;
  flex-direction: column;
  max-height: min(94vh, 94dvh);
  border-radius: inherit;
  overflow: hidden;
  background: var(--sd-surface);
  box-shadow: var(--sd-shadow-bar);
}
.sheet-handle { flex: none; width: 36px; height: 4px; margin: var(--sd-s2) auto; border-radius: var(--sd-r-pill); background: var(--sd-line); }
.sheet-heading { flex: none; display: flex; align-items: center; gap: var(--sd-s3); padding: var(--sd-s2) var(--sd-s4) var(--sd-s3); border-bottom: 1px solid var(--sd-line); }
.sheet-heading > div:nth-child(2) { flex: 1; }
.sheet-heading p { margin-top: var(--sd-s1); color: var(--sd-brand-strong); font-size: var(--sd-fs-small); font-weight: var(--sd-fw-semi); }
.sheet-body { display: grid; gap: var(--sd-s3); min-height: 0; padding: var(--sd-s3) var(--sd-s4) var(--sd-s4); overflow-y: auto; overscroll-behavior: contain; }
.product-description, .selection-note { color: var(--sd-ink-2); font-size: var(--sd-fs-small); }
.option-group { min-width: 0; padding: 0; border: 0; }
.option-group legend { padding: 0; margin-bottom: var(--sd-s2); font-size: var(--sd-fs-small); font-weight: var(--sd-fw-bold); }
.option-buttons { display: flex; flex-wrap: wrap; align-items: center; gap: var(--sd-s2); }
.panel > .option-buttons { margin-top: var(--sd-s2); }
.topping-list { display: grid; gap: var(--sd-s1); }
.control.topping { justify-content: flex-start; width: 100%; text-align: left; }
.radio-dot { position: relative; width: 16px; height: 16px; box-sizing: border-box; border: 1px solid var(--sd-muted); border-radius: var(--sd-r-pill); }
.topping.selected .radio-dot { border-color: var(--sd-brand); }
.topping.selected .radio-dot::after { position: absolute; inset: 3px; border-radius: inherit; background: var(--sd-brand); content: ''; }
.topping-price { margin-left: auto; }
.sheet-footer { flex: none; display: grid; gap: var(--sd-s2); padding: var(--sd-s2) var(--sd-s4) calc(var(--sd-s3) + env(safe-area-inset-bottom, 0px)); border-top: 1px solid var(--sd-line); }
.quantity-row strong { font-size: var(--sd-fs-small); }
.stepper { display: flex; align-items: center; gap: var(--sd-s2); }
.stepper span { min-width: 24px; text-align: center; font-weight: var(--sd-fw-bold); }
.stepper .control { border-radius: var(--sd-r-pill); padding: 0; }

@media (max-width: 340px) {
  .cart-bar .control svg { display: none; }
  .cart-summary strong { font-size: var(--sd-fs-h2); }
}
@media (prefers-reduced-motion: reduce) {
  .option-dialog[open], .cup-count, .success-mark :deep(path) { animation: none; }
}
</style>
