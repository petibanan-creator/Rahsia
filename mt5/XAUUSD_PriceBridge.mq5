#property strict

input string BridgeURL = "http://127.0.0.1:5000/mt5";
input int PublishEverySeconds = 2;
input int CandleCount = 100;

string GetCandles(ENUM_TIMEFRAMES tf)
{
   MqlRates rates[];
   ArraySetAsSeries(rates,false);
   int count = CopyRates(_Symbol,tf,1,CandleCount,rates);
   string json = "[";
   for(int i=0;i<count;i++)
   {
      if(i>0) json += ",";
      json += StringFormat(
         "{\"open\":%.5f,\"high\":%.5f,\"low\":%.5f,\"close\":%.5f}",
         rates[i].open,rates[i].high,
         rates[i].low,rates[i].close);
   }
   return json + "]";
}

int OnInit()
{
   EventSetTimer(PublishEverySeconds);
   return INIT_SUCCEEDED;
}

void OnDeinit(const int reason)
{
   EventKillTimer();
}

void OnTimer()
{
   MqlTick tick;
   if(!SymbolInfoTick(_Symbol,tick)) return;

   string payload = "{\"symbol\":\""+_Symbol+"\"";
   payload += ",\"bid\":"+DoubleToString(tick.bid,_Digits);
   payload += ",\"ask\":"+DoubleToString(tick.ask,_Digits);
   payload += ",\"M5\":"+GetCandles(PERIOD_M5);
   payload += ",\"M15\":"+GetCandles(PERIOD_M15);
   payload += ",\"H1\":"+GetCandles(PERIOD_H1);
   payload += "}";

   char data[],result[];
   string headers="Content-Type: application/json\r\n";
   string response;
   StringToCharArray(payload,data,0,WHOLE_ARRAY,CP_UTF8);
   ArrayResize(data,ArraySize(data)-1);

   int code=WebRequest("POST",BridgeURL,headers,5000,data,result,response);
   if(code!=200)
      Print("Bridge HTTP: ",code," Error: ",GetLastError());
}
