package sa.elm.mojaz

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.oppwa.mobile.connect.checkout.meta.CheckoutActivityResult
import com.oppwa.mobile.connect.checkout.meta.CheckoutActivityResultContract
import com.oppwa.mobile.connect.checkout.meta.CheckoutSettings
import com.oppwa.mobile.connect.checkout.meta.CheckoutStorePaymentDetailsMode
import com.oppwa.mobile.connect.exception.PaymentError
import com.oppwa.mobile.connect.exception.PaymentException
import com.oppwa.mobile.connect.payment.BrandsValidation
import com.oppwa.mobile.connect.payment.CheckoutInfo
import com.oppwa.mobile.connect.payment.ImagesRequest
import com.oppwa.mobile.connect.payment.PaymentParams
import com.oppwa.mobile.connect.payment.card.CardPaymentParams
import com.oppwa.mobile.connect.payment.token.TokenPaymentParams
import com.oppwa.mobile.connect.provider.*
import io.flutter.embedding.android.FlutterFragmentActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.util.*


class MainActivity : FlutterFragmentActivity(),
    ITransactionListener, MethodChannel.Result {
    private val CHANNEL = "sa.elm.mojaz/channel"
    private var checkoutid: String? = ""
    private var Result: MethodChannel.Result? = null
    private var type: String? = ""
    private var number: String? = null
    private var holder: String? = null
    private var cvv: String? = null
    private var year: String? = null
    private var month: String? = null
    private var brand: String? = null
    private var mode: String? = ""
    private var STCPAY: String? = ""
    private var language: String? = ""
    var paymentProvider = OppPaymentProvider(this@MainActivity, Connect.ProviderMode.TEST)
    private val handler = Handler(Looper.getMainLooper())
    var checkoutSettings: CheckoutSettings? = null
    fun check(ccNumber: String?): Boolean {
        var sum = 0
        var alternate = false
        for (i in ccNumber!!.length - 1 downTo 0) {
            var n = ccNumber.substring(i, i + 1).toInt()
            if (alternate) {
                n *= 2
                if (n > 9) {
                    n = n % 10 + 1
                }
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }

    override fun success(result: Any?) {
        handler.post { Result?.success(result.toString()) }
    }


    override fun error(
        errorCode: String, errorMessage: String?, errorDetails: Any?
    ) {
        handler.post { Result!!.error(errorCode, errorMessage, errorDetails) }
    }

    override fun notImplemented() {
        handler.post { Result!!.notImplemented() }
    }

    var transaction: Transaction? = null
    var MadaRegex = ""
    var ptMadaVExp: String? = ""
    var ptMadaMExp: String? = ""
    var brands: String? = ""
    var istoken: String? = ""
    var token: String? = ""
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            CHANNEL
        ).setMethodCallHandler { call, result ->
            Result = result
            if (call.method == "gethyperpayresponse") {
                type = call.argument("type")
                mode = call.argument("mode")
                brands = call.argument("brand")
                STCPAY = call.argument("STCPAY")
                checkoutid = call.argument("checkoutid")
                language = call.argument("language")
                if (type == "ReadyUI") {
                    openCheckoutUI(checkoutid!!)
                } else {
                    number = call.argument("card_number")
                    holder = call.argument("holder_name")
                    year = call.argument("year")
                    month = call.argument("month")
                    cvv = call.argument("cvv")
                    ptMadaVExp = call.argument("MadaRegexV")
                    ptMadaMExp = call.argument("MadaRegexM")
                    istoken = call.argument("istoken")
                    token = call.argument("token")
                    openCustomUI(checkoutid!!)
                }
            } else {
                error("1", "Method name is not found", "")
            }
        }


        // new MethodChannel(flutterEngine.getDartExecutor().getBinaryMessenger(), CHANNEL).setMethodCallHandler(hand);
    }

    private fun openCheckoutUI(checkoutId: String) {
        //val paymentBrands: MutableSet<String> = LinkedHashSet()
        val paymentBrands = hashSetOf("")
        checkoutSettings = CheckoutSettings(
            checkoutId, paymentBrands,
            Connect.ProviderMode.TEST
        )

        if (brands == "credit") {
            paymentBrands.add("MADA")
            paymentBrands.add("VISA")
            paymentBrands.add("MASTER")
        } else if (brands == "STC_PAY") {
            paymentBrands.add("STC_PAY")
        }


        if (mode == "LIVE") {
            checkoutSettings = CheckoutSettings(
                checkoutId, paymentBrands,
                Connect.ProviderMode.LIVE
            )
        }
        if (language == "ar") {
            checkoutSettings!!.setLocale("ar_AR")
            setLocale(this, "ar_AR")
            // window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        } else {
            checkoutSettings!!.setLocale("en")
            setLocale(this, "en")
            //window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        checkoutSettings!!.setSTCPayQrCodeRequired(false)
        val componentName = ComponentName(
            packageName, CheckoutBroadcastReceiver::class.java.name
        )
        checkoutSettings!!.storePaymentDetailsMode = CheckoutStorePaymentDetailsMode.PROMPT
        checkoutSettings!!.setTotalAmountRequired(true)

        startCheckout()

    }

    private val checkoutLauncher =
        registerForActivityResult(CheckoutActivityResultContract()) { result: CheckoutActivityResult ->
            handleCheckoutResult(result)
        }

    private fun startCheckout() {
        checkoutLauncher.launch(checkoutSettings)
    }

    private fun handleCheckoutResult(result: CheckoutActivityResult) {
        if (result.isCanceled) {

            Toast.makeText(baseContext, "canceled", Toast.LENGTH_LONG).show()

            error("2", "Canceled", "")

            return
        }

        if (result.isErrored) {
            // error occurred during the checkout process
            val error = result.paymentError

            Toast.makeText(baseContext, "error", Toast.LENGTH_LONG).show()

            checkNotNull(error)
            Log.e("errorrr", error.errorInfo!!)

            Log.e("errorrr2", error.errorCode.toString())

            Log.e("errorrr3", error.errorMessage)

            Log.e("errorrr4", error.describeContents().toString())

            error("3", "Checkout Result Error", "")

            return
        }

        val transaction = result.transaction
        val resourcePath = result.resourcePath

        if (transaction != null) {
            if (transaction.transactionType === TransactionType.SYNC) {
                // request payment status
                success("SYNC")
            } else {
                // wait for the asynchronous transaction callback in the onNewIntent()
            }
        }
    }

    private fun openCustomUI(checkoutid: String) {
        Toast.makeText(baseContext, "Waiting..", Toast.LENGTH_LONG).show()
        if (mode == "LIVE") {
            paymentProvider = OppPaymentProvider(this@MainActivity, Connect.ProviderMode.LIVE)
        }
        if (STCPAY == "enabled") {
            try {
                val paymentParams = PaymentParams(checkoutid, "STC_PAY")
                paymentParams.shopperResultUrl = "sa.elm.mojaz.payment://result"
                val transaction = Transaction(paymentParams)
                paymentProvider.setThreeDSWorkflowListener { this@MainActivity }
                paymentProvider.submitTransaction(transaction, this@MainActivity)
            } catch (e: PaymentException) {
                e.printStackTrace()
            }
        } else if (istoken == "true") {
            if (!CardPaymentParams.isCvvValid(cvv)) {
                Toast.makeText(baseContext, "CVV is Invalid", Toast.LENGTH_LONG).show()
            } else {
                try {
                    val paymentParams = TokenPaymentParams(
                        checkoutid,
                        token!!, " ", cvv
                    )

                    paymentParams.shopperResultUrl = "sa.elm.mojaz.payment://result"
                    val transaction = Transaction(paymentParams)
                    paymentProvider.setThreeDSWorkflowListener { this@MainActivity }
                    paymentProvider.submitTransaction(transaction, this@MainActivity)
                } catch (e: PaymentException) {
                    e.printStackTrace()
                }
            }
        } else {
            val result = check(number)
            if (!result) {
                Toast.makeText(baseContext, "Card Number is Invalid", Toast.LENGTH_LONG).show()
            } else if (!CardPaymentParams.isNumberValid(number, true)) {
                Toast.makeText(baseContext, "Card Number is Invalid", Toast.LENGTH_LONG).show()
            } else if (!CardPaymentParams.isHolderValid(holder)) {
                Toast.makeText(baseContext, "Card Holder is Invalid", Toast.LENGTH_LONG).show()
            } else if (!CardPaymentParams.isExpiryYearValid(year)) {
                Toast.makeText(baseContext, "Expiry Year is Invalid", Toast.LENGTH_LONG).show()
            } else if (!CardPaymentParams.isExpiryMonthValid(month)) {
                Toast.makeText(baseContext, "Expiry Month is Invalid", Toast.LENGTH_LONG).show()
            } else if (!CardPaymentParams.isCvvValid(cvv)) {
                Toast.makeText(baseContext, "CVV is Invalid", Toast.LENGTH_LONG).show()
            } else {
                val firstnumber = number!![0].toString()

                // To add MADA
                if (brands == "mada") {
                    val bin = number!!.substring(0, 6)
                    val madaRegex = ptMadaMExp!!.toRegex()
                    if (bin.matches(madaRegex) || bin.matches(madaRegex)) {
                        brand = "MADA"
                    } else {
                        Toast.makeText(
                            this@MainActivity,
                            "This card is not Mada card",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    if (firstnumber == "4") {
                        brand = "VISA"
                    } else if (firstnumber == "5") {
                        brand = "MASTER"
                    }
                }
                try {
                    val paymentParams: PaymentParams = CardPaymentParams(
                        checkoutid,
                        brand!!,
                        number!!,
                        holder,
                        month,
                        year,
                        cvv
                    )
                    paymentParams.shopperResultUrl = "sa.elm.mojaz.payment://result"
                    val transaction = Transaction(paymentParams)
                    paymentProvider.setThreeDSWorkflowListener { this@MainActivity }
                    paymentProvider.submitTransaction(transaction, this@MainActivity)
                } catch (e: PaymentException) {
                    e.printStackTrace()
                }
            }
        }
    }

    override fun brandsValidationRequestSucceeded(brandsValidation: BrandsValidation) {}
    override fun brandsValidationRequestFailed(paymentError: PaymentError) {}
    override fun imagesRequestSucceeded(imagesRequest: ImagesRequest) {}
    override fun imagesRequestFailed() {}
    override fun paymentConfigRequestSucceeded(checkoutInfo: CheckoutInfo) {}
    override fun paymentConfigRequestFailed(paymentError: PaymentError) {}
    override fun transactionCompleted(transaction: Transaction) {
        if (transaction == null) {
            return
        }
        if (transaction.transactionType == TransactionType.SYNC) {
            success("SYNC")
        } else {
            /* wait for the callback in the s */
            val uri = Uri.parse(transaction.redirectUrl)
            val intent2 = Intent(Intent.ACTION_VIEW, uri)
            startActivity(intent2)
        }
    }

    override fun transactionFailed(transaction: Transaction, paymentError: PaymentError) {}


    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.scheme == "sa.elm.mojaz.payment") {
            success("success")
        }
    }

    fun setLocale(activity: Activity, languageCode: String?) {
        val locale = Locale(languageCode)
        Locale.setDefault(locale)
        val resources: Resources = activity.getResources()
        val config: Configuration = resources.getConfiguration()
        config.setLocale(locale)
        resources.updateConfiguration(config, resources.getDisplayMetrics())
    }

}

