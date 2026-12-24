package fin.pulse
import android.app.Activity
import android.content.Intent
import android.widget.*
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.LazyListState
import androidx.paging.compose.LazyPagingItems

internal object Bench {
 fun ready(activity:Activity,field:EditText,button:Button) {}
 fun forward(from:Intent,to:Intent) {}
 @Composable fun home(open:()->Unit) {}
 @Composable fun list(state:LazyListState,items:LazyPagingItems<Transaction>) {}
}
