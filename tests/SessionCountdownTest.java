import com.gladbox.driftscroll.SessionCountdown;
public class SessionCountdownTest {
 public static void main(String[] args){
  SessionCountdown limited=new SessionCountdown(1);
  limited.advance(59999);
  if(limited.expired()||!SessionCountdown.display(limited.remaining()).equals("00:00:01"))throw new AssertionError("Early expiry");
  long paused=limited.remaining();
  if(limited.remaining()!=paused)throw new AssertionError("Pause advanced");
  limited.advance(1);if(!limited.expired())throw new AssertionError("Did not expire");
  limited.advance(5000);if(limited.remaining()!=0)throw new AssertionError("Negative time");
  SessionCountdown unlimited=new SessionCountdown(0);unlimited.advance(Long.MAX_VALUE);
  if(unlimited.expired()||unlimited.limited())throw new AssertionError("Unlimited timer expired");
  SessionCountdown large=new SessionCountdown(Integer.MAX_VALUE);
  if(large.remaining()!=Integer.MAX_VALUE*60000L)throw new AssertionError("Overflow");
  if(!SessionCountdown.display(3661000).equals("01:01:01"))throw new AssertionError("Display");
  boolean rejected=false;try{new SessionCountdown(-1);}catch(IllegalArgumentException e){rejected=true;}
  if(!rejected)throw new AssertionError("Negative minutes accepted");
  System.out.println("PASS: session expiry boundary, unlimited sessions, active-time advancement, duration display, large values");
 }
}
