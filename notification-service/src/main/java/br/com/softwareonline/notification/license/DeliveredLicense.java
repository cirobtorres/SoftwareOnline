package br.com.softwareonline.notification.license;

/**
 * A decrypted key, only in memory while the e-mail is built. toString hides the key.
 */
public record DeliveredLicense(String licenseKeyId, String orderItemId, String title, int unitIndex, String key) {
    @Override
    public String toString() {
        return "DeliveredLicense[id=" + licenseKeyId + ", item=" + orderItemId + ", unit=" + unitIndex + "]";
    }
}
