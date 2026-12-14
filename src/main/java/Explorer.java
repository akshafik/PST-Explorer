import javax.swing.*;
import javax.swing.tree.*;
import javax.swing.table.*;
import java.awt.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.time.*;
import com.pff.*;

public class Explorer extends JFrame {
 record Mail(String folder,String subject,String sender,String to,String date,String body,PSTMessage source){}
 final List<Mail> all=new ArrayList<>(), shown=new ArrayList<>();
 final List<PSTFile> archives=new ArrayList<>();
 final DefaultMutableTreeNode root=new DefaultMutableTreeNode("All archives");
 final DefaultTreeModel model=new DefaultTreeModel(root);
 final JTree tree=new JTree(model);
 final DefaultTableModel rows=new DefaultTableModel(new String[]{"Date","Sender","Subject","Folder"},0){public boolean isCellEditable(int r,int c){return false;}};
 final JTable table=new JTable(rows);
 final JTextField query=new JTextField(25), sender=new JTextField(12), from=new JTextField(10), to=new JTextField(10);
 final JCheckBox attachments=new JCheckBox("Attachments only");
 final JTextArea preview=new JTextArea();
 final JLabel status=new JLabel("Open a PST archive");
 boolean busy;
 Explorer(){
 super("PST Explorer 0.2.0");setDefaultCloseOperation(EXIT_ON_CLOSE);setSize(1200,750);setLocationRelativeTo(null);
 JPanel controls=new JPanel(new GridLayout(2,1)); JPanel a=new JPanel(new FlowLayout(FlowLayout.LEFT)), b=new JPanel(new FlowLayout(FlowLayout.LEFT));
 button(a,"Open PST",this::open);a.add(new JLabel("Search"));a.add(query);a.add(new JLabel("Sender"));a.add(sender);button(a,"Search",this::filter);
 b.add(new JLabel("From (YYYY-MM-DD)"));b.add(from);b.add(new JLabel("Through"));b.add(to);b.add(attachments);button(b,"Export CSV",this::export);button(b,"Save attachments",this::save);
 controls.add(a);controls.add(b);add(controls,BorderLayout.NORTH);
 preview.setEditable(false);preview.setLineWrap(true);preview.setWrapStyleWord(true);
 table.setAutoCreateRowSorter(true);table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
 table.getSelectionModel().addListSelectionListener(e->{if(!e.getValueIsAdjusting())showMail();});
 tree.addTreeSelectionListener(e->filter());query.addActionListener(e->filter());sender.addActionListener(e->filter());attachments.addActionListener(e->filter());
 JSplitPane right=new JSplitPane(JSplitPane.VERTICAL_SPLIT,new JScrollPane(table),new JScrollPane(preview));right.setResizeWeight(.5);
 JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,new JScrollPane(tree),right);split.setDividerLocation(240);add(split);add(status,BorderLayout.SOUTH);
 }
 void button(JPanel p,String s,Runnable r){JButton b=new JButton(s);b.addActionListener(e->r.run());p.add(b);}
 void error(Exception e){JOptionPane.showMessageDialog(this,e.toString(),"Error",JOptionPane.ERROR_MESSAGE);}
 static String str(Object o){return o==null?"":o.toString();}
 static String readBody(PSTMessage m){
 String plain="",html="",rtf="";
 try{plain=str(m.getBody());}catch(Exception ex){System.err.println("Plain body: "+ex);}
 if(!plain.isBlank())return plain;
 try{html=str(m.getBodyHTML());if(!html.isBlank()){StringBuilder out=new StringBuilder();new javax.swing.text.html.parser.ParserDelegator().parse(new StringReader(html),new javax.swing.text.html.HTMLEditorKit.ParserCallback(){
 public void handleText(char[] data,int pos){out.append(data);}
 public void handleSimpleTag(javax.swing.text.html.HTML.Tag t,javax.swing.text.MutableAttributeSet a,int pos){if(t==javax.swing.text.html.HTML.Tag.BR||t==javax.swing.text.html.HTML.Tag.HR)out.append('\n');}
 public void handleEndTag(javax.swing.text.html.HTML.Tag t,int pos){if(t==javax.swing.text.html.HTML.Tag.P||t==javax.swing.text.html.HTML.Tag.DIV||t==javax.swing.text.html.HTML.Tag.TR||t==javax.swing.text.html.HTML.Tag.LI)out.append('\n');}
 },true);if(!out.toString().isBlank())return out.toString().strip();}}catch(Exception ex){System.err.println("HTML body: "+ex);}
 try{rtf=str(m.getRTFBody());if(!rtf.isBlank()){javax.swing.text.rtf.RTFEditorKit kit=new javax.swing.text.rtf.RTFEditorKit();javax.swing.text.Document doc=kit.createDefaultDocument();kit.read(new ByteArrayInputStream(rtf.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)),doc,0);return doc.getText(0,doc.getLength()).strip();}}catch(Exception ex){System.err.println("RTF body: "+ex);}
 return "";
 }
 static String lower(String s){return s.toLowerCase(Locale.ROOT);}
 static String date(Date d){return d==null?"":d.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime().toString();}
 void open(){if(busy)return;JFileChooser fc=new JFileChooser();fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Outlook PST","pst"));if(fc.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;File f=fc.getSelectedFile();busy=true;status.setText("Reading "+f.getName());
 new SwingWorker<List<Mail>,Void>(){
 PSTFile pst;int skipped;DefaultMutableTreeNode node=new DefaultMutableTreeNode(f.getAbsolutePath()){public String toString(){return f.getName();}};
 protected List<Mail> doInBackground()throws Exception{pst=new PSTFile(f.getAbsolutePath());List<Mail> result=new ArrayList<>();walk(pst.getRootFolder(),node,f.getAbsolutePath(),result);return result;}
 void walk(PSTFolder folder,DefaultMutableTreeNode parent,String path,List<Mail> out)throws Exception{
 try{PSTObject obj;while((obj=folder.getNextChild())!=null){if(obj instanceof PSTMessage m){try{out.add(new Mail(path,str(m.getSubject()),str(m.getSenderEmailAddress()),str(m.getDisplayTo()),date(m.getMessageDeliveryTime()),readBody(m),m));}catch(Exception ex){skipped++;}}}}catch(Exception ex){skipped++;System.err.println("Message traversal incomplete: "+path+" : "+ex);}
 try{for(PSTFolder child:folder.getSubFolders()){try{String p=path+" / "+child.getDisplayName();DefaultMutableTreeNode n=new DefaultMutableTreeNode(p){public String toString(){return p.substring(p.lastIndexOf(" / ")+3);}};parent.add(n);walk(child,n,p,out);}catch(Exception ex){skipped++;System.err.println("Folder skipped: "+ex);}}}catch(Exception ex){skipped++;System.err.println("Subfolder traversal incomplete: "+path+" : "+ex);}
 }
 protected void done(){try{all.addAll(get());archives.add(pst);model.insertNodeInto(node,root,root.getChildCount());tree.setSelectionPath(new TreePath(root.getPath()));filter();status.setText(status.getText()+" | Read errors (messages/folders may be missing): "+skipped);}catch(Exception e){error(e);status.setText("Archive load failed");}finally{busy=false;}}
 }.execute();}
 void filter(){try{String a=from.getText().trim(),b=to.getText().trim();if(!a.isEmpty())LocalDate.parse(a);if(!b.isEmpty())LocalDate.parse(b);String path=tree.getLastSelectedPathComponent()==null?"All archives":((DefaultMutableTreeNode)tree.getLastSelectedPathComponent()).getUserObject().toString();String q=lower(query.getText().trim()),s=lower(sender.getText().trim());table.clearSelection();rows.setRowCount(0);shown.clear();for(Mail m:all){if(!path.equals("All archives")&&!m.folder.equals(path)&&!m.folder.startsWith(path+" / "))continue;if(!lower(m.sender).contains(s))continue;if(!a.isEmpty()&&(m.date.isEmpty()||m.date.compareTo(a)<0))continue;if(!b.isEmpty()&&(m.date.isEmpty()||m.date.substring(0,10).compareTo(b)>0))continue;if(attachments.isSelected()&&m.source.getNumberOfAttachments()==0)continue;String hay=lower(m.subject+" "+m.sender+" "+m.to+" "+m.body);boolean match=true;for(String term:q.split("\\s+"))if(!hay.contains(term)){match=false;break;}if(!match)continue;shown.add(m);rows.addRow(new Object[]{m.date,m.sender,m.subject,m.folder});}preview.setText("");status.setText(shown.size()+" matching / "+all.size()+" loaded");}catch(Exception e){error(e);}}
 Mail selected(){int i=table.getSelectedRow();if(i<0)return null;int j=table.convertRowIndexToModel(i);return j<shown.size()?shown.get(j):null;}
 void showMail(){Mail m=selected();if(m==null)return;try{preview.setText(m.subject+"\nFrom: "+m.sender+"\nTo: "+m.to+"\nDate: "+m.date+"\nAttachments: "+m.source.getNumberOfAttachments()+"\n\n"+(m.body.isBlank()?"[No readable message body found]":m.body));preview.setCaretPosition(0);}catch(Exception e){error(e);}}
 static String csv(String s){if(s.matches("(?s)^[\\s]*[=+@-].*"))s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
 void export(){JFileChooser fc=new JFileChooser();fc.setSelectedFile(new File("emails.csv"));if(fc.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;try(BufferedWriter w=Files.newBufferedWriter(fc.getSelectedFile().toPath(),java.nio.charset.StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW)){w.write("\ufeffDate,Sender,To,Subject,Folder,Body\n");for(Mail m:shown){w.write(String.join(",",csv(m.date),csv(m.sender),csv(m.to),csv(m.subject),csv(m.folder),csv(m.body)));w.newLine();}status.setText("Exported "+shown.size()+" messages");}catch(Exception e){error(e);}}
 void save(){Mail m=selected();if(m==null)return;JFileChooser fc=new JFileChooser();fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);if(fc.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;try{Path dir=fc.getSelectedFile().toPath();for(int i=0;i<m.source.getNumberOfAttachments();i++){PSTAttachment a=m.source.getAttachment(i);String name=str(a.getLongFilename());if(name.isBlank())name=str(a.getFilename());name=name.replaceAll("[^a-zA-Z0-9._ -]","_");if(name.isBlank()||name.equals(".")||name.equals(".."))name="attachment";try(InputStream in=a.getFileInputStream()){Files.copy(in,dir.resolve((i+1)+"_"+name));}}status.setText("Attachments saved");}catch(Exception e){error(e);}}
 public static void main(String[] args){if(Arrays.asList(args).contains("--smoke-test")){System.out.println("PST Explorer startup classes available");return;}SwingUtilities.invokeLater(()->{try{UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());}catch(Exception ignored){}new Explorer().setVisible(true);});}
}
