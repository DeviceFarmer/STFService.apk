package jp.co.cyberagent.stf.query;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.accounts.AccountManagerFuture;
import android.accounts.AuthenticatorException;
import android.accounts.OperationCanceledException;
import android.content.Context;
import android.util.Log;

import com.google.protobuf.GeneratedMessageLite;
import com.google.protobuf.InvalidProtocolBufferException;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import jp.co.cyberagent.stf.proto.Wire;

public class DoRemoveAccountResponder extends AbstractResponder {
    private static final String TAG = DoRemoveAccountResponder.class.getSimpleName();

    public DoRemoveAccountResponder(Context context) {
        super(context);
    }

    @Override
    public GeneratedMessageLite respond(Wire.Envelope envelope) throws InvalidProtocolBufferException {
        Wire.DoRemoveAccountRequest request =
                Wire.DoRemoveAccountRequest.parseFrom(envelope.getMessage());

        AccountManager am = AccountManager.get(context);
        Account[] accounts = am.getAccountsByType(request.getType());
        AccountManagerFuture<Boolean> success = null;
        boolean successResult = false;

        try {
            if(request.hasAccount()) {
                for (Account account : accounts) {
                    if(account.name.equals(request.getAccount())) {
                        success = am.removeAccount(account, null, null);
                    }
                }
            }
            else {
                for (Account account : accounts) {
                    success = am.removeAccount(account, null, null);
                }
            }

            if(success != null) {
                successResult = success.getResult(APP_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            }
        } catch (SecurityException e) {
            // Newer Android versions only let the app that manages the accounts remove them
            Log.w(TAG, "Not allowed to remove the account", e);
        } catch (OperationCanceledException e) {
            // Also after the time limit
            Log.w(TAG, "The account was not removed", e);
        } catch (IOException e) {
            Log.w(TAG, "Unable to remove the account", e);
        } catch (AuthenticatorException e) {
            Log.w(TAG, "Unable to remove the account", e);
        }

        return Wire.Envelope.newBuilder()
                .setId(envelope.getId())
                .setType(Wire.MessageType.DO_REMOVE_ACCOUNT)
                .setMessage(Wire.DoRemoveAccountResponse.newBuilder()
                        .setSuccess(successResult)
                        .build()
                        .toByteString())
                .build();
    }

    @Override
    public void cleanup() {
        // No-op
    }
}
