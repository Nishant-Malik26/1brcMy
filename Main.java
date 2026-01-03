import java.util.*;
import java.lang.*;
import java.io.*;
import java.nio.file.*;
public class Main {
public static void main (String []args) throws IOException {

//System.out.println("Hello From Java");
Path path = Path.of("..","..", "1brc" , "1brc", "measurements.txt");
List<WeatherStation> list = new ArrayList<WeatherStation>();
BufferedReader in = Files.newBufferedReader(path);
while(in.readLine() != null) {
	String line = in.readLine();
	String [] split = line.split(";");
	double inter = Double.parseDouble(split[1]);
	WeatherStation ws = new WeatherStation(split[0]);
	if(list.contains(ws)){
		int idx = list.indexOf(ws);
		if (idx != -1) {
			WeatherStation wsMod = list.get(idx);
			wsMod.count++;
			wsMod.max = Math.max(wsMod.max, inter);
			wsMod.min = Math.min(wsMod.min, inter);
			wsMod.sum += inter;
		}

	}
	else {
		ws.max = inter;
		ws.min = inter;
		ws.count = 1;
		ws.sum = inter;
		list.add(ws);
	}		

	//System.out.println(split[0]);
}
in.close();
Path outPath = Path.of("output.txt");

BufferedWriter out = Files.newBufferedWriter(outPath,StandardOpenOption.CREATE,StandardOpenOption.WRITE);
out.write("{ ", 0, 2);
for (WeatherStation t : list){
	double mean = t.sum/t.count;
	String outputLine = t.name+ "="+ t.min+"/" + mean+ "/"+ t.max+ ",";
	out.write(outputLine, 0, outputLine.length()); 
}
out.write(" }", 0,2);
out.close();
}

public static class WeatherStation {
public String name;
public int count;
public double max;
public double min;
public double sum;

public WeatherStation(String name, int count, double min, double max, double sum){
this.name = name;
this.count = count;
this.min = min;
this.max = max;
this.sum = sum;
}

public WeatherStation(String name){
this.name = name;
}

@Override
public boolean equals(Object o){
WeatherStation other = (WeatherStation)o;
if(other.name.equals(this.name)){
return true;
}
else {
return false;
}
}

@Override
public int hashCode(){
return this.name.hashCode();
}

}
}
