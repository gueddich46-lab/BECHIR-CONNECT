package com.bechir.connect;

import com.journeyapps.barcodescanner.CaptureActivity;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;
import com.journeyapps.barcodescanner.Size;

/** Keep QR scanning upright with a square, density-aware scanning area. */
public final class PortraitCaptureActivity extends CaptureActivity {
 @Override protected DecoratedBarcodeView initializeContent() {
  DecoratedBarcodeView scanner=super.initializeContent();
  android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
  int side=Math.min(Math.round(280*metrics.density), Math.round(Math.min(metrics.widthPixels,metrics.heightPixels)*0.78f));
  scanner.getBarcodeView().setFramingRectSize(new Size(side,side));
  return scanner;
 }
}
